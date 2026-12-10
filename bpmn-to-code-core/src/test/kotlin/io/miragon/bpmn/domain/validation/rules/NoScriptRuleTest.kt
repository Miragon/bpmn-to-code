package io.miragon.bpmn.domain.validation.rules

import io.miragon.bpmn.domain.shared.EngineExtension
import io.miragon.bpmn.domain.shared.EventDefinitionInstance
import io.miragon.bpmn.domain.shared.EventShape
import io.miragon.bpmn.domain.shared.FlowNodeDefinition
import io.miragon.bpmn.domain.shared.GatewayKind
import io.miragon.bpmn.domain.shared.ProcessEngine
import io.miragon.bpmn.domain.shared.SequenceFlowDefinition
import io.miragon.bpmn.domain.shared.TaskKind
import io.miragon.bpmn.domain.testProcessModel
import io.miragon.bpmn.domain.validation.model.Severity
import io.miragon.bpmn.domain.validation.model.SingleModelValidationContext
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

class NoScriptRuleTest {

    private val underTest = NoScriptRule()

    @Test
    fun `reports a script task`() {
        // given: a process with a script task next to a service task
        val model = testProcessModel(
            flowNodes = listOf(
                FlowNodeDefinition.Activity.Task(id = "scriptTask_calculateRate", kind = TaskKind.SCRIPT),
                FlowNodeDefinition.Activity.Task(id = "serviceTask_orderBike", kind = TaskKind.SERVICE),
            ),
        )

        // when
        val violations = underTest.validate(SingleModelValidationContext(model = model, engine = ProcessEngine.ZEEBE))

        // then: only the script task is reported, as an error
        assertThat(violations).singleElement().satisfies({
            assertThat(it.elementId).isEqualTo("scriptTask_calculateRate")
            assertThat(it.severity).isEqualTo(Severity.ERROR)
            assertThat(it.message).contains("Script task")
        })
    }

    @Test
    fun `reports an inline script in a listener or an input mapping, once per element`() {
        // given: a service task whose execution listener and input parameter each carry a script
        val scriptedListener = EngineExtension(
            type = "camunda:executionListener",
            attributes = mapOf("event" to "start"),
            children = listOf(EngineExtension(type = "camunda:script", attributes = mapOf("scriptFormat" to "groovy"), body = "rate = 42")),
        )
        val scriptedInput = EngineExtension(
            type = "camunda:inputOutput",
            children = listOf(
                EngineExtension(
                    type = "camunda:inputParameter",
                    attributes = mapOf("name" to "rate"),
                    children = listOf(EngineExtension(type = "camunda:script", attributes = mapOf("scriptFormat" to "javascript"), body = "42")),
                ),
            ),
        )
        val model = testProcessModel(
            flowNodes = listOf(
                FlowNodeDefinition.Activity.Task(
                    id = "serviceTask_orderBike",
                    kind = TaskKind.SERVICE,
                    extensions = listOf(scriptedListener, scriptedInput),
                ),
            ),
        )

        // when
        val violations = underTest.validate(SingleModelValidationContext(model = model, engine = ProcessEngine.CAMUNDA_7))

        // then: the task is reported once
        assertThat(violations).singleElement().satisfies({
            assertThat(it.elementId).isEqualTo("serviceTask_orderBike")
            assertThat(it.message).contains("Inline script")
        })
    }

    @Test
    fun `accepts listeners and mappings without a script`() {
        // given: a delegate-expression listener and an expression input parameter
        val model = testProcessModel(
            flowNodes = listOf(
                FlowNodeDefinition.Activity.Task(
                    id = "serviceTask_orderBike",
                    kind = TaskKind.SERVICE,
                    extensions = listOf(
                        EngineExtension(type = "camunda:executionListener", attributes = mapOf("delegateExpression" to $$"${auditListener}")),
                        EngineExtension(
                            type = "camunda:inputOutput",
                            children = listOf(EngineExtension(type = "camunda:inputParameter", attributes = mapOf("name" to "rate"), body = $$"${rate}")),
                        ),
                    ),
                ),
            ),
        )

        // when / then
        assertThat(underTest.validate(SingleModelValidationContext(model = model, engine = ProcessEngine.CAMUNDA_7))).isEmpty()
    }

    @Test
    fun `reports a Zeebe script task once, not again for its zeebe script element`() {
        // given: a Zeebe script task, which carries its FEEL expression in a zeebe:script extension
        val model = testProcessModel(
            flowNodes = listOf(
                FlowNodeDefinition.Activity.Task(
                    id = "scriptTask_calculateRate",
                    kind = TaskKind.SCRIPT,
                    extensions = listOf(EngineExtension(type = "zeebe:script", attributes = mapOf("expression" to "=42", "resultVariable" to "rate"))),
                ),
            ),
        )

        // when
        val violations = underTest.validate(SingleModelValidationContext(model = model, engine = ProcessEngine.ZEEBE))

        // then
        assertThat(violations).singleElement().satisfies({ assertThat(it.message).contains("Script task") })
    }

    @Test
    fun `reports a script condition on a sequence flow and accepts an expression condition`() {
        // given: two flows out of a gateway, one with a groovy condition and one with a JUEL expression
        val model = testProcessModel(
            flowNodes = listOf(FlowNodeDefinition.Gateway(id = "gateway_isSolvent", kind = GatewayKind.EXCLUSIVE)),
            sequenceFlows = listOf(
                SequenceFlowDefinition(
                    id = "flow_isSolventToConcludeContract",
                    sourceRef = "gateway_isSolvent",
                    targetRef = "subProcess_concludeContract",
                    conditionExpression = "solvent == true",
                    conditionLanguage = "groovy",
                ),
                SequenceFlowDefinition(
                    id = "flow_isSolventToCollectRejections",
                    sourceRef = "gateway_isSolvent",
                    targetRef = "gateway_collectRejections",
                    conditionExpression = $$"${!solvent}",
                ),
            ),
        )

        // when
        val violations = underTest.validate(SingleModelValidationContext(model = model, engine = ProcessEngine.CAMUNDA_7))

        // then: only the scripted flow is reported, naming its language
        assertThat(violations).singleElement().satisfies({
            assertThat(it.elementId).isEqualTo("flow_isSolventToConcludeContract")
            assertThat(it.message).contains("groovy")
        })
    }

    @Test
    fun `reports a script condition on a conditional event`() {
        // given: a conditional catch event whose condition is a javascript script
        val model = testProcessModel(
            flowNodes = listOf(
                FlowNodeDefinition.Event(
                    id = "event_stockLow",
                    shape = EventShape.INTERMEDIATE_CATCH_EVENT,
                    eventDefinitions = listOf(EventDefinitionInstance.Conditional(expression = "stock < 5", language = "javascript")),
                ),
            ),
        )

        // when
        val violations = underTest.validate(SingleModelValidationContext(model = model, engine = ProcessEngine.CAMUNDA_7))

        // then
        assertThat(violations).singleElement().satisfies({
            assertThat(it.elementId).isEqualTo("event_stockLow")
            assertThat(it.message).contains("javascript")
        })
    }
}
