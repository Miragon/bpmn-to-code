package io.miragon.bpmn.domain.validation.rules

import io.miragon.bpmn.domain.ProcessModel
import io.miragon.bpmn.domain.shared.FlowNodeDefinition
import io.miragon.bpmn.domain.validation.SingleModelValidationRule
import io.miragon.bpmn.domain.validation.model.Severity
import io.miragon.bpmn.domain.validation.model.SingleModelValidationContext
import io.miragon.bpmn.domain.validation.model.ValidationViolation

/**
 * Opt-in rule: every branch of an exclusive or inclusive gateway has a condition, except its default flow. Zeebe
 * rejects such a model at deployment; Camunda 7 and Operaton take a branch without a condition as if it were `true`,
 * so the process silently follows the wrong path.
 */
class GatewayBranchWithoutConditionRule : SingleModelValidationRule {
    override val id = "gateway-branch-without-condition"
    override val severity = Severity.ERROR

    override fun validate(context: SingleModelValidationContext): List<ValidationViolation> {
        val model = context.model
        val decidingGateways = model.allFlowNodes.filterIsInstance<FlowNodeDefinition.Gateway>()
            .filter { it.choosesBranchesByCondition() }
        return decidingGateways.flatMap { gateway -> branchesWithoutCondition(gateway, model) }
    }

    private fun branchesWithoutCondition(
        gateway: FlowNodeDefinition.Gateway,
        model: ProcessModel,
    ): List<ValidationViolation> {
        val processId = model.processId
        val message = "Branch of gateway '${gateway.id}' has no condition and is not its default flow: $ADD_CONDITION"
        val offendingBranches = model.graph.outgoingFlowsOf(gateway).filterNot { it.isDefault || it.hasCondition }
        return offendingBranches.map { violation(processId = processId, elementId = it.id, message = message) }
    }

    private companion object {
        const val ADD_CONDITION = "give it a condition or make it the gateway's default flow."
    }
}
