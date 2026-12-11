package io.miragon.bpmn.domain.validation.rules

import io.miragon.bpmn.domain.ProcessModel
import io.miragon.bpmn.domain.shared.ProcessEngine
import io.miragon.bpmn.domain.validation.SingleModelValidationRule
import io.miragon.bpmn.domain.validation.model.Severity
import io.miragon.bpmn.domain.validation.model.SingleModelValidationContext
import io.miragon.bpmn.domain.validation.model.ValidationViolation

/**
 * Opt-in rule: a Camunda 7 or Operaton process states how long the engine keeps the history of its instances, in a
 * form the engine accepts, and, when [maxDays] is given, no longer than that.
 *
 * Since Camunda 7.20 the engine rejects the deployment of a process without `historyTimeToLive`, unless
 * `enforceHistoryTimeToLive` is switched off; Operaton inherits this. The engine accepts a number of days (`180`) or an
 * ISO-8601 duration in days (`P180D`) and rejects anything else. Zeebe has no such attribute, and a process that is not
 * executable is never deployed, so neither is checked.
 */
class HistoryTimeToLiveRule(private val maxDays: Int? = null) : SingleModelValidationRule {

    init {
        require(maxDays == null || maxDays >= 0) { "maxDays must not be negative, but was $maxDays" }
    }

    override val id = "history-time-to-live"
    override val severity = Severity.ERROR

    override fun validate(context: SingleModelValidationContext): List<ValidationViolation> {
        val model = context.model
        val engine = context.engine
        val engineEnforcesHistoryTimeToLive = engine in ENGINES_ENFORCING_HISTORY_TIME_TO_LIVE
        if (!engineEnforcesHistoryTimeToLive || !model.isExecutable) return emptyList()
        val problem = problemOf(model, engine) ?: return emptyList()
        return listOf(violation(processId = model.processId, message = problem))
    }

    private fun problemOf(model: ProcessModel, engine: ProcessEngine): String? {
        val historyTimeToLive = model.historyTimeToLive ?: return missingMessage(engine)
        val days = daysOf(historyTimeToLive) ?: return invalidMessage(historyTimeToLive, engine)
        if (maxDays != null && days > maxDays) return tooLongMessage(days, maxDays)
        return null
    }

    /**
     * The days [historyTimeToLive] stands for, or `null` where the engine cannot read it.
     */
    private fun daysOf(historyTimeToLive: String): Int? {
        val match = NUMBER_OF_DAYS.matchEntire(historyTimeToLive) ?: return null
        val (isoDays, plainDays) = match.destructured
        return isoDays.ifEmpty { plainDays }.toIntOrNull()
    }

    private fun missingMessage(engine: ProcessEngine): String = "${engine.displayName} rejects the deployment of a " +
        "process without historyTimeToLive: $STATE_DAYS"

    private fun invalidMessage(historyTimeToLive: String, engine: ProcessEngine): String = "${engine.displayName} " +
        "rejects historyTimeToLive '$historyTimeToLive': $STATE_DAYS"

    private fun tooLongMessage(days: Int, maxDays: Int): String = "historyTimeToLive of $days days exceeds the " +
        "maximum of $maxDays days."

    private companion object {
        val ENGINES_ENFORCING_HISTORY_TIME_TO_LIVE = setOf(ProcessEngine.CAMUNDA_7, ProcessEngine.OPERATON)
        val NUMBER_OF_DAYS = Regex("""P(\d+)D|(\d+)""")
        const val STATE_DAYS = "state a number of days (180) or an ISO-8601 duration in days (P180D)."
    }
}
