package io.miragon.bpmn.domain.validation.rules

import io.miragon.bpmn.domain.ProcessModel
import io.miragon.bpmn.domain.shared.EngineExtension
import io.miragon.bpmn.domain.shared.EventDefinitionInstance
import io.miragon.bpmn.domain.shared.EventShape
import io.miragon.bpmn.domain.shared.FlowNodeDefinition
import io.miragon.bpmn.domain.shared.GatewayKind
import io.miragon.bpmn.domain.shared.ProcessEngine
import io.miragon.bpmn.domain.shared.ProcessEngine.CAMUNDA_7
import io.miragon.bpmn.domain.shared.SequenceFlowDefinition
import io.miragon.bpmn.domain.shared.TaskImplementation
import io.miragon.bpmn.domain.shared.TaskKind
import io.miragon.bpmn.domain.testProcessModel
import io.miragon.bpmn.domain.validation.model.Severity
import io.miragon.bpmn.domain.validation.model.SingleModelValidationContext
import io.miragon.bpmn.domain.validation.model.ValidationViolation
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
        val violations = validate(model)

        // then: only the script task is reported, as an error
        assertThat(violations).singleElement().satisfies({
            assertThat(it.elementId).isEqualTo("scriptTask_calculateRate")
            assertThat(it.severity).isEqualTo(Severity.ERROR)
            assertThat(it.message).contains("Script task")
        })
    }

    @Test
    fun `reports a Zeebe script task once, not again for its zeebe script element`() {
        // given: a Zeebe script task, which carries its FEEL expression in a zeebe:script extension
        val model = testProcessModel(
            flowNodes = listOf(
                FlowNodeDefinition.Activity.Task(
                    id = "scriptTask_calculateRate",
                    kind = TaskKind.SCRIPT,
                    extensions = listOf(
                        EngineExtension(
                            type = "zeebe:script",
                            attributes = mapOf("expression" to "=42", "resultVariable" to "rate"),
                        ),
                    ),
                ),
            ),
        )

        // when
        val violations = validate(model, engine = ProcessEngine.ZEEBE)

        // then
        assertThat(violations).singleElement().satisfies({ assertThat(it.message).contains("Script task") })
    }

    @Test
    fun `accepts a script task that a job worker implements`() {
        // given: a Zeebe script task with a zeebe:taskDefinition, i.e. code in a worker
        val model = testProcessModel(
            flowNodes = listOf(
                FlowNodeDefinition.Activity.Task(
                    id = "scriptTask_calculateRate",
                    kind = TaskKind.SCRIPT,
                    implementation = TaskImplementation.JobWorker(jobType = "miravelo.calculateRate"),
                ),
            ),
        )

        // when / then
        assertThat(validate(model, engine = ProcessEngine.ZEEBE)).isEmpty()
    }

    @Test
    fun `reports a script in a listener or an input mapping, once per element`() {
        // given: a service task whose execution listener and input parameter each carry a script
        val inputScript = EngineExtension(
            type = "camunda:inputParameter",
            attributes = mapOf("name" to "rate"),
            children = listOf(groovyScript(body = "42")),
        )
        val model = testProcessModel(
            flowNodes = listOf(
                FlowNodeDefinition.Activity.Task(
                    id = "serviceTask_orderBike",
                    kind = TaskKind.SERVICE,
                    extensions = listOf(
                        scriptedListener(event = "start"),
                        EngineExtension(type = "camunda:inputOutput", children = listOf(inputScript)),
                    ),
                ),
            ),
        )

        // when
        val violations = validate(model)

        // then: the task is reported once
        assertThat(violations).singleElement().satisfies({
            assertThat(it.elementId).isEqualTo("serviceTask_orderBike")
            assertThat(it.message).contains("listener or input/output mapping")
        })
    }

    @Test
    fun `accepts listeners and mappings without a script`() {
        // given: a delegate-expression listener and an expression input parameter
        val expressionInput = EngineExtension(
            type = "camunda:inputParameter",
            attributes = mapOf("name" to "rate"),
            body = $$"${rate}",
        )
        val model = testProcessModel(
            flowNodes = listOf(
                FlowNodeDefinition.Activity.Task(
                    id = "serviceTask_orderBike",
                    kind = TaskKind.SERVICE,
                    extensions = listOf(
                        EngineExtension(
                            type = "camunda:executionListener",
                            attributes = mapOf("delegateExpression" to $$"${auditListener}"),
                        ),
                        EngineExtension(type = "camunda:inputOutput", children = listOf(expressionInput)),
                    ),
                ),
            ),
        )

        // when / then
        assertThat(validate(model)).isEmpty()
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
        val violations = validate(model)

        // then: only the scripted flow is reported, naming its language
        assertThat(violations).singleElement().satisfies({
            assertThat(it.elementId).isEqualTo("flow_isSolventToConcludeContract")
            assertThat(it.message).contains("groovy")
        })
    }

    @Test
    fun `reports a script listener on a sequence flow`() {
        // given: a flow whose take listener runs a script
        val model = testProcessModel(
            sequenceFlows = listOf(
                SequenceFlowDefinition(
                    id = "flow_isSolventToCollectRejections",
                    sourceRef = "gateway_isSolvent",
                    targetRef = "gateway_collectRejections",
                    extensions = listOf(scriptedListener(event = "take")),
                ),
            ),
        )

        // when
        val violations = validate(model)

        // then
        assertThat(violations).singleElement().satisfies({
            assertThat(it.elementId).isEqualTo("flow_isSolventToCollectRejections")
            assertThat(it.message).contains("listener")
        })
    }

    @Test
    fun `reports a script listener on the process itself`() {
        // given: a process whose start listener runs a script
        val processListeners = listOf(scriptedListener(event = "start"))
        val model = testProcessModel(processId = "bikeLeasing").copy(extensions = processListeners)

        // when
        val violations = validate(model)

        // then: reported for the process, not for an element
        assertThat(violations).singleElement().satisfies({
            assertThat(it.processId).isEqualTo("bikeLeasing")
            assertThat(it.elementId).isNull()
            assertThat(it.message).contains("Process listener")
        })
    }

    @Test
    fun `reports a script condition on a conditional event`() {
        // given: a conditional catch event whose condition is a javascript script
        val stockLow = EventDefinitionInstance.Conditional(expression = "stock < 5", language = "javascript")
        val model = testProcessModel(
            flowNodes = listOf(
                FlowNodeDefinition.Event(
                    id = "event_stockLow",
                    shape = EventShape.INTERMEDIATE_CATCH_EVENT,
                    eventDefinitions = listOf(stockLow),
                ),
            ),
        )

        // when
        val violations = validate(model)

        // then
        assertThat(violations).singleElement().satisfies({
            assertThat(it.elementId).isEqualTo("event_stockLow")
            assertThat(it.message).contains("javascript")
        })
    }

    private fun validate(model: ProcessModel, engine: ProcessEngine = CAMUNDA_7): List<ValidationViolation> {
        val context = SingleModelValidationContext(model = model, engine = engine)
        return underTest.validate(context)
    }

    private fun scriptedListener(event: String): EngineExtension {
        val listenerScript = groovyScript(body = "rate = 42")
        return EngineExtension(
            type = "camunda:executionListener",
            attributes = mapOf("event" to event),
            children = listOf(listenerScript),
        )
    }

    private fun groovyScript(body: String): EngineExtension {
        val attributes = mapOf("scriptFormat" to "groovy")
        return EngineExtension(type = "camunda:script", attributes = attributes, body = body)
    }
}
