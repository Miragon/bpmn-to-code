package io.miragon.bpmn.domain.validation.rules

import io.miragon.bpmn.domain.ProcessModel
import io.miragon.bpmn.domain.shared.ProcessEngine
import io.miragon.bpmn.domain.testProcessModel
import io.miragon.bpmn.domain.validation.model.Severity
import io.miragon.bpmn.domain.validation.model.SingleModelValidationContext
import io.miragon.bpmn.domain.validation.model.ValidationViolation
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource

class MissingHistoryTimeToLiveRuleTest {

    private val underTest = MissingHistoryTimeToLiveRule()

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
    @EnumSource(ProcessEngine::class, names = ["CAMUNDA_7", "OPERATON"])
    fun `accepts a process with a history time to live`(engine: ProcessEngine) {
        // given
        val model = testProcessModel(processId = "bikeLeasing", historyTimeToLive = "180")

        // when
        val violations = validate(model, engine)

        // then
        assertThat(violations).isEmpty()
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

    private fun validate(model: ProcessModel, engine: ProcessEngine): List<ValidationViolation> {
        val context = SingleModelValidationContext(model = model, engine = engine)
        return underTest.validate(context)
    }
}
