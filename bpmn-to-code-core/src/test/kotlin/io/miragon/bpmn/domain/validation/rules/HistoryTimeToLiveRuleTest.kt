package io.miragon.bpmn.domain.validation.rules

import io.miragon.bpmn.domain.ProcessModel
import io.miragon.bpmn.domain.shared.ProcessEngine
import io.miragon.bpmn.domain.testProcessModel
import io.miragon.bpmn.domain.validation.model.Severity
import io.miragon.bpmn.domain.validation.model.SingleModelValidationContext
import io.miragon.bpmn.domain.validation.model.ValidationViolation
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource
import org.junit.jupiter.params.provider.ValueSource

class HistoryTimeToLiveRuleTest {

    private val underTest = HistoryTimeToLiveRule()

    @ParameterizedTest
    @EnumSource(ProcessEngine::class, names = ["CAMUNDA_7", "OPERATON"])
    fun `reports a process without a history time to live`(engine: ProcessEngine) {
        // given: an executable process that states no history time to live
        val model = testProcessModel(processId = "bikeLeasing", historyTimeToLive = null)

        // when
        val violations = validate(model, engine)

        // then: the process itself is reported, as an error
        assertThat(violations).singleElement().satisfies({
            assertThat(it.processId).isEqualTo("bikeLeasing")
            assertThat(it.elementId).isNull()
            assertThat(it.severity).isEqualTo(Severity.ERROR)
            assertThat(it.message).contains("historyTimeToLive")
        })
    }

    @ParameterizedTest
    @ValueSource(strings = ["180", "P180D", "0"])
    fun `accepts a number of days and an ISO-8601 duration in days`(historyTimeToLive: String) {
        // given
        val model = testProcessModel(processId = "bikeLeasing", historyTimeToLive = historyTimeToLive)

        // when
        val violations = validate(model, ProcessEngine.CAMUNDA_7)

        // then
        assertThat(violations).isEmpty()
    }

    @ParameterizedTest
    @ValueSource(strings = ["-1", "180 days", "P6M", "PT24H", "P180", "180D", "\${ttl}", "99999999999"])
    fun `reports a history time to live the engine cannot read`(historyTimeToLive: String) {
        // given
        val model = testProcessModel(processId = "bikeLeasing", historyTimeToLive = historyTimeToLive)

        // when
        val violations = validate(model, ProcessEngine.OPERATON)

        // then: the message names the rejected value
        assertThat(violations).singleElement().satisfies({
            assertThat(it.processId).isEqualTo("bikeLeasing")
            assertThat(it.message).contains("'$historyTimeToLive'")
        })
    }

    @ParameterizedTest
    @ValueSource(strings = ["181", "P181D"])
    fun `reports a history time to live above the maximum`(historyTimeToLive: String) {
        // given: a maximum of 180 days
        val rule = HistoryTimeToLiveRule(maxDays = 180)
        val model = testProcessModel(processId = "bikeLeasing", historyTimeToLive = historyTimeToLive)

        // when
        val violations = validate(model = model, engine = ProcessEngine.CAMUNDA_7, rule = rule)

        // then
        assertThat(violations).singleElement().satisfies({
            assertThat(it.processId).isEqualTo("bikeLeasing")
            assertThat(it.message).isEqualTo("historyTimeToLive of 181 days exceeds the maximum of 180 days.")
        })
    }

    @ParameterizedTest
    @ValueSource(strings = ["180", "P180D", "30"])
    fun `accepts a history time to live up to the maximum`(historyTimeToLive: String) {
        // given
        val rule = HistoryTimeToLiveRule(maxDays = 180)
        val model = testProcessModel(processId = "bikeLeasing", historyTimeToLive = historyTimeToLive)

        // when
        val violations = validate(model = model, engine = ProcessEngine.CAMUNDA_7, rule = rule)

        // then
        assertThat(violations).isEmpty()
    }

    @Test
    fun `rejects a negative maximum`() {
        assertThatThrownBy { HistoryTimeToLiveRule(maxDays = -1) }
            .isInstanceOf(IllegalArgumentException::class.java)
            .hasMessageContaining("-1")
    }

    @Test
    fun `ignores a Zeebe process, which has no history time to live`() {
        // given
        val model = testProcessModel(processId = "bikeLeasing", historyTimeToLive = null)

        // when
        val violations = validate(model, ProcessEngine.ZEEBE)

        // then
        assertThat(violations).isEmpty()
    }

    @Test
    fun `ignores a process that is not executable, since the engine does not deploy it`() {
        // given
        val model = testProcessModel(processId = "bikeLeasing", isExecutable = false, historyTimeToLive = null)

        // when
        val violations = validate(model, ProcessEngine.CAMUNDA_7)

        // then
        assertThat(violations).isEmpty()
    }

    private fun validate(
        model: ProcessModel,
        engine: ProcessEngine,
        rule: HistoryTimeToLiveRule = underTest,
    ): List<ValidationViolation> {
        val context = SingleModelValidationContext(model = model, engine = engine)
        return rule.validate(context)
    }
}
