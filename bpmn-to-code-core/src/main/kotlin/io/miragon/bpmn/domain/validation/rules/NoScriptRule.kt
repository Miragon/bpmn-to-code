package io.miragon.bpmn.domain.validation.rules

import io.miragon.bpmn.domain.ProcessModel
import io.miragon.bpmn.domain.shared.EngineExtension
import io.miragon.bpmn.domain.shared.EventDefinitionInstance
import io.miragon.bpmn.domain.shared.FlowNodeDefinition
import io.miragon.bpmn.domain.shared.SequenceFlowDefinition
import io.miragon.bpmn.domain.shared.TaskKind
import io.miragon.bpmn.domain.validation.SingleModelValidationRule
import io.miragon.bpmn.domain.validation.model.Severity
import io.miragon.bpmn.domain.validation.model.SingleModelValidationContext
import io.miragon.bpmn.domain.validation.model.ValidationViolation

/**
 * Opt-in rule: the model carries no scripts. Logic in a script runs untested inside the engine; it belongs in code
 * that is tested, behind a service task, a listener or an expression on process variables.
 *
 * Reports script tasks that no job worker implements, on every engine. On Camunda 7 / Operaton it also reports the
 * `script` of a listener or input/output parameter, on the process, an element or a sequence flow, and conditions
 * written in a script language. Each element is reported once.
 */
class NoScriptRule : SingleModelValidationRule {

    override val id = "no-script"
    override val severity = Severity.ERROR

    override fun validate(context: SingleModelValidationContext): List<ValidationViolation> {
        val model = context.model
        val scriptsInProcess = scriptsInProcess(model)
        val scriptsInFlowNodes = scriptsInFlowNodes(model)
        val scriptsInSequenceFlows = scriptsInSequenceFlows(model)
        return scriptsInProcess + scriptsInFlowNodes + scriptsInSequenceFlows
    }

    private fun scriptsInProcess(model: ProcessModel): List<ValidationViolation> {
        if (!model.extensions.hasScript()) return emptyList()
        return listOf(violation(processId = model.processId, message = PROCESS_LISTENER))
    }

    private fun scriptsInFlowNodes(model: ProcessModel): List<ValidationViolation> {
        val processId = model.processId
        return model.allFlowNodes.mapNotNull { node ->
            scriptMessageOf(node)?.let { violation(processId = processId, elementId = node.id, message = it) }
        }
    }

    private fun scriptsInSequenceFlows(model: ProcessModel): List<ValidationViolation> {
        val processId = model.processId
        return model.graph.allSequenceFlows.mapNotNull { flow ->
            scriptMessageOf(flow)?.let { violation(processId = processId, elementId = flow.id, message = it) }
        }
    }

    /**
     * A script task is reported as such and not again for the `zeebe:script` element it carries.
     */
    private fun scriptMessageOf(node: FlowNodeDefinition): String? {
        if (node is FlowNodeDefinition.Activity.Task && node.kind == TaskKind.SCRIPT) {
            return SCRIPT_TASK.takeIf { node.implementation == null }
        }
        val conditionLanguage = (node as? FlowNodeDefinition.Event)?.scriptConditionLanguage()
        return when {
            conditionLanguage != null -> scriptConditionMessage(conditionLanguage)
            node.extensions.hasScript() -> "Script in a listener or input/output mapping: $MOVE_TO_DELEGATE"
            else -> null
        }
    }

    private fun scriptMessageOf(flow: SequenceFlowDefinition): String? = when {
        flow.conditionLanguage != null -> scriptConditionMessage(flow.conditionLanguage)
        flow.extensions.hasScript() -> "Script in a listener: $MOVE_TO_DELEGATE"
        else -> null
    }

    private fun FlowNodeDefinition.Event.scriptConditionLanguage(): String? {
        val conditions = eventDefinitions.filterIsInstance<EventDefinitionInstance.Conditional>()
        return conditions.firstNotNullOfOrNull { it.language }
    }

    private fun List<EngineExtension>.hasScript(): Boolean = any { it.containsElement(SCRIPT_ELEMENT) }

    private fun scriptConditionMessage(language: String): String = "Condition is a $language script: $USE_EXPRESSION"

    private companion object {
        const val SCRIPT_ELEMENT = "script"
        const val MOVE_TO_DELEGATE = "move its logic into tested code, e.g. a delegate."
        const val USE_EXPRESSION = "use an expression on process variables that tested code sets."
        const val PROCESS_LISTENER = "Process listener runs a script: $MOVE_TO_DELEGATE"
        const val SCRIPT_TASK = "Script task: move its logic into tested code behind a service task."
    }
}
