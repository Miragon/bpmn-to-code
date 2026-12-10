package io.miragon.bpmn.domain.validation.rules

import io.miragon.bpmn.domain.ProcessModel
import io.miragon.bpmn.domain.shared.FlowNodeDefinition
import io.miragon.bpmn.domain.shared.GatewayKind
import io.miragon.bpmn.domain.shared.ProcessEngine
import io.miragon.bpmn.domain.shared.SequenceFlowDefinition
import io.miragon.bpmn.domain.shared.SubProcessKind
import io.miragon.bpmn.domain.testProcessModel
import io.miragon.bpmn.domain.validation.model.Severity
import io.miragon.bpmn.domain.validation.model.SingleModelValidationContext
import io.miragon.bpmn.domain.validation.model.ValidationViolation
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

class GatewayBranchWithoutConditionRuleTest {

    private val underTest = GatewayBranchWithoutConditionRule()

    private val branchToConcludeContract = SequenceFlowDefinition(
        id = "flow_isSolventToConcludeContract",
        sourceRef = "gateway_isSolvent",
        targetRef = "subProcess_concludeContract",
    )

    private val branchToCollectRejections = SequenceFlowDefinition(
        id = "flow_isSolventToCollectRejections",
        sourceRef = "gateway_isSolvent",
        targetRef = "gateway_collectRejections",
    )

    @Test
    fun `reports a branch of an exclusive gateway that has neither a condition nor the default`() {
        // given: gateway_isSolvent forks into a conditioned branch and one without a condition
        val model = solvencyCheck(
            GatewayKind.EXCLUSIVE,
            branchToConcludeContract.copy(conditionExpression = "\${solvent}"),
            branchToCollectRejections,
        )

        // when
        val violations = validate(model)

        // then: the branch without a condition is reported, naming its gateway
        assertThat(violations).singleElement().satisfies({
            assertThat(it.elementId).isEqualTo("flow_isSolventToCollectRejections")
            assertThat(it.severity).isEqualTo(Severity.ERROR)
            assertThat(it.message).contains("gateway_isSolvent")
        })
    }

    @Test
    fun `accepts a branch without a condition when it is the default flow`() {
        // given: the "No" branch is the gateway's default flow
        val model = solvencyCheck(
            GatewayKind.EXCLUSIVE,
            branchToConcludeContract.copy(conditionExpression = "\${solvent}"),
            branchToCollectRejections.copy(isDefault = true),
        )

        // when
        val violations = validate(model)

        // then
        assertThat(violations).isEmpty()
    }

    @Test
    fun `reports every branch of an inclusive gateway that has no condition`() {
        // given: an inclusive gateway whose two branches both lack a condition
        val model = solvencyCheck(GatewayKind.INCLUSIVE, branchToConcludeContract, branchToCollectRejections)

        // when
        val violations = validate(model)

        // then
        assertThat(violations.map { it.elementId })
            .containsExactly("flow_isSolventToConcludeContract", "flow_isSolventToCollectRejections")
    }

    @Test
    fun `accepts branches of a parallel gateway, which take no conditions`() {
        // given
        val model = solvencyCheck(GatewayKind.PARALLEL, branchToConcludeContract, branchToCollectRejections)

        // when
        val violations = validate(model)

        // then
        assertThat(violations).isEmpty()
    }

    @Test
    fun `accepts a gateway with a single outgoing flow, such as a join`() {
        // given
        val model = solvencyCheck(GatewayKind.EXCLUSIVE, branchToCollectRejections)

        // when
        val violations = validate(model)

        // then
        assertThat(violations).isEmpty()
    }

    @Test
    fun `reports a branch without a condition inside a sub-process`() {
        // given: the solvency check sits inside a sub-process
        val solvencyCheck = solvencyCheck(
            GatewayKind.EXCLUSIVE,
            branchToConcludeContract.copy(conditionExpression = "\${solvent}"),
            branchToCollectRejections,
        )
        val subProcess = FlowNodeDefinition.Activity.SubProcess(
            id = "subProcess_checkSolvency",
            kind = SubProcessKind.PLAIN,
            flowNodes = solvencyCheck.flowNodes,
            sequenceFlows = solvencyCheck.sequenceFlows,
        )
        val model = testProcessModel(processId = "bikeLeasing", flowNodes = listOf(subProcess))

        // when
        val violations = validate(model)

        // then
        assertThat(violations).singleElement().satisfies({
            assertThat(it.elementId).isEqualTo("flow_isSolventToCollectRejections")
        })
    }

    private fun validate(model: ProcessModel): List<ValidationViolation> {
        val context = SingleModelValidationContext(model, ProcessEngine.CAMUNDA_7)
        return underTest.validate(context)
    }

    private fun solvencyCheck(kind: GatewayKind, vararg branches: SequenceFlowDefinition): ProcessModel {
        val flows = branches.toList()
        val outgoing = flows.mapNotNull { it.id }
        val gateway = FlowNodeDefinition.Gateway(id = "gateway_isSolvent", kind = kind, outgoing = outgoing)
        return testProcessModel(processId = "bikeLeasing", flowNodes = listOf(gateway), sequenceFlows = flows)
    }
}
