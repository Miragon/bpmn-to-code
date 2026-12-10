package io.miragon.bpmn.domain.validation.rules

import io.miragon.bpmn.domain.shared.ProcessEngine
import io.miragon.bpmn.domain.validation.SingleModelValidationRule
import io.miragon.bpmn.domain.validation.model.Severity
import io.miragon.bpmn.domain.validation.model.SingleModelValidationContext
import io.miragon.bpmn.domain.validation.model.ValidationViolation

/**
 * Opt-in rule: a Camunda 7 or Operaton process states how long the engine keeps the history of its instances.
 *
 * Since Camunda 7.20 the engine rejects the deployment of a process without `historyTimeToLive`, unless
 * `enforceHistoryTimeToLive` is switched off; Operaton inherits this. Zeebe has no such attribute, and a process
 * that is not executable is never deployed, so neither is checked.
 */
class MissingHistoryTimeToLiveRule : SingleModelValidationRule {

    override val id = "missing-history-time-to-live"
    override val severity = Severity.ERROR

    override fun validate(context: SingleModelValidationContext): List<ValidationViolation> {
        val model = context.model
        val engineEnforcesHistoryTimeToLive = context.engine in ENGINES_ENFORCING_HISTORY_TIME_TO_LIVE
        val isDeployable = model.isExecutable
        val historyTimeToLiveIsMissing = model.historyTimeToLive == null
        if (engineEnforcesHistoryTimeToLive && isDeployable && historyTimeToLiveIsMissing) {
            return listOf(violation(processId = model.processId, message = missingMessage(context.engine)))
        }
        return emptyList()
    }

    private fun missingMessage(engine: ProcessEngine): String = "${engine.displayName} rejects the deployment of a " +
        "process without historyTimeToLive: set it on the process, e.g. to 180 days."

    private companion object {
        val ENGINES_ENFORCING_HISTORY_TIME_TO_LIVE = setOf(ProcessEngine.CAMUNDA_7, ProcessEngine.OPERATON)
    }
}
