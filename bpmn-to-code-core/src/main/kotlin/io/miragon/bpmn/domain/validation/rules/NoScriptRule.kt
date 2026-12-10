package io.miragon.bpmn.domain.validation.rules

import io.miragon.bpmn.domain.shared.EventDefinitionInstance
import io.miragon.bpmn.domain.shared.FlowNodeDefinition
import io.miragon.bpmn.domain.shared.TaskKind
import io.miragon.bpmn.domain.validation.SingleModelValidationRule
import io.miragon.bpmn.domain.validation.model.Severity
import io.miragon.bpmn.domain.validation.model.SingleModelValidationContext
import io.miragon.bpmn.domain.validation.model.ValidationViolation

/**
 * Opt-in rule: the model carries no scripts. Logic in a script runs untested inside the engine; it belongs in code
 * that is tested, behind a service task, a listener or an expression on process variables.
 *
 * Reports script tasks on every engine, and on Camunda 7 / Operaton the inline `script` of a listener or input/output
 * parameter and conditions written in a script language. Each element is reported once.
 */
class NoScriptRule : SingleModelValidationRule {

    override val id = "no-script"
    override val severity = Severity.ERROR

    override fun validate(context: SingleModelValidationContext): List<ValidationViolation> {
        val processId = context.model.processId
        val nodeViolations = context.model.allFlowNodes.mapNotNull { node ->
            val message = scriptMessageOf(node) ?: return@mapNotNull null
            violation(processId = processId, elementId = node.id, message = message)
        }
        val flowViolations = context.model.graph.allSequenceFlows.mapNotNull { flow ->
            val language = flow.conditionLanguage ?: return@mapNotNull null
            violation(processId = processId, elementId = flow.id, message = scriptConditionMessage(language))
        }
        return nodeViolations + flowViolations
    }

    private fun scriptMessageOf(node: FlowNodeDefinition): String? {
        if (node is FlowNodeDefinition.Activity.Task && node.kind == TaskKind.SCRIPT) {
            return "Script task: move its logic into tested code behind a service task."
        }
        val conditionLanguage = (node as? FlowNodeDefinition.Event)?.eventDefinitions
            ?.filterIsInstance<EventDefinitionInstance.Conditional>()?.firstNotNullOfOrNull { it.language }
        if (conditionLanguage != null) return scriptConditionMessage(conditionLanguage)
        if (node.extensions.any { it.containsElement(SCRIPT_ELEMENT) }) {
            return "Inline script in a listener or input/output mapping: move its logic into tested code, e.g. a delegate."
        }
        return null
    }

    private fun scriptConditionMessage(language: String): String = "Condition is a $language script: use an expression on process variables that tested code sets."

    private companion object {
        const val SCRIPT_ELEMENT = "script"
    }
}
