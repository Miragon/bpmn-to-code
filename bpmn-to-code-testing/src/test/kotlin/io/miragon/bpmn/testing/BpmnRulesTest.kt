package io.miragon.bpmn.testing

import io.miragon.bpmn.domain.shared.ProcessEngine
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource

class BpmnRulesTest {

    @Test
    fun `all() returns the rules of every generation and the unreferenced-root-element rule`() {
        val rules = BpmnRules.all()
        assertThat(rules).hasSize(14).contains(BpmnRules.ENGINE_MISMATCH, BpmnRules.UNREFERENCED_ROOT_ELEMENT)
    }

    @Test
    fun `all rules have unique ids`() {
        val ids = BpmnRules.all().map { it.id }
        assertThat(ids).doesNotHaveDuplicates()
    }

    @Test
    fun `each constant has the expected rule id`() {
        assertThat(BpmnRules.MISSING_SERVICE_TASK_IMPLEMENTATION.id).isEqualTo("missing-service-task-implementation")
        assertThat(BpmnRules.MISSING_MESSAGE_NAME.id).isEqualTo("missing-message-name")
        assertThat(BpmnRules.MISSING_ERROR_DEFINITION.id).isEqualTo("missing-error-definition")
        assertThat(BpmnRules.MISSING_SIGNAL_NAME.id).isEqualTo("missing-signal-name")
        assertThat(BpmnRules.MISSING_TIMER_DEFINITION.id).isEqualTo("missing-timer-definition")
        assertThat(BpmnRules.MISSING_CALLED_ELEMENT.id).isEqualTo("missing-called-element")
        assertThat(BpmnRules.MISSING_ELEMENT_ID.id).isEqualTo("missing-element-id")
        assertThat(BpmnRules.EMPTY_PROCESS.id).isEqualTo("empty-process")
        assertThat(BpmnRules.MISSING_PROCESS_ID.id).isEqualTo("missing-process-id")
        assertThat(BpmnRules.COLLISION_DETECTION.id).isEqualTo("collision-detection")
        assertThat(BpmnRules.RESERVED_ELEMENT_NAME.id).isEqualTo("reserved-element-name")
        assertThat(BpmnRules.SHARED_DEFINITION_COLLISION.id).isEqualTo("shared-definition-collision")
        assertThat(BpmnRules.ENGINE_MISMATCH.id).isEqualTo("engine-mismatch")
    }

    @Test
    fun `constants are included in all()`() {
        val all = BpmnRules.all()
        assertThat(all).contains(
            BpmnRules.MISSING_SERVICE_TASK_IMPLEMENTATION,
            BpmnRules.MISSING_MESSAGE_NAME,
            BpmnRules.MISSING_ERROR_DEFINITION,
            BpmnRules.MISSING_SIGNAL_NAME,
            BpmnRules.MISSING_TIMER_DEFINITION,
            BpmnRules.MISSING_CALLED_ELEMENT,
            BpmnRules.MISSING_ELEMENT_ID,
            BpmnRules.EMPTY_PROCESS,
            BpmnRules.MISSING_PROCESS_ID,
            BpmnRules.COLLISION_DETECTION,
            BpmnRules.SHARED_DEFINITION_COLLISION,
        )
    }

    @Test
    fun `optional rules are not part of all()`() {
        assertThat(BpmnRules.all()).doesNotContain(
            BpmnRules.TIMER_CRON_SYNTAX,
            BpmnRules.TIMER_ISO8601_SYNTAX,
            BpmnRules.NO_SCRIPT,
            BpmnRules.HISTORY_TIME_TO_LIVE,
        )
        assertThat(BpmnRules.all().map { it.id }).doesNotContain(
            BpmnRules.CALL_ACTIVITY_TARGET_EXISTS.id,
            BpmnRules.UNCAUGHT_MESSAGE_THROW.id,
            BpmnRules.UNCAUGHT_SIGNAL_THROW.id,
            BpmnRules.UNPUBLISHED_SIGNAL_CATCH.id,
        )
    }

    @Test
    fun `optional rule constants have the expected ids`() {
        assertThat(BpmnRules.TIMER_CRON_SYNTAX.id).isEqualTo("timer-cron-syntax")
        assertThat(BpmnRules.TIMER_ISO8601_SYNTAX.id).isEqualTo("timer-iso8601-syntax")
        assertThat(BpmnRules.CALL_ACTIVITY_TARGET_EXISTS.id).isEqualTo("call-activity-target-exists")
        assertThat(BpmnRules.UNCAUGHT_MESSAGE_THROW.id).isEqualTo("uncaught-message-throw")
        assertThat(BpmnRules.UNCAUGHT_SIGNAL_THROW.id).isEqualTo("uncaught-signal-throw")
        assertThat(BpmnRules.UNPUBLISHED_SIGNAL_CATCH.id).isEqualTo("unpublished-signal-catch")
        assertThat(BpmnRules.NO_SCRIPT.id).isEqualTo("no-script")
        assertThat(BpmnRules.HISTORY_TIME_TO_LIVE.id).isEqualTo("history-time-to-live")
        assertThat(BpmnRules.historyTimeToLive(maxDays = 180).id).isEqualTo("history-time-to-live")
    }

    @ParameterizedTest
    @CsvSource("bpmn/c7, CAMUNDA_7", "bpmn/operaton, OPERATON", "bpmn/zeebe, ZEEBE")
    fun `the MiraVelo models carry no scripts`(directory: String, engine: ProcessEngine) {
        BpmnValidator
            .fromClasspath(directory)
            .engine(engine)
            .withRules(BpmnRules.NO_SCRIPT)
            .validate()
            .assertNoViolations(BpmnRules.NO_SCRIPT.id)
    }

    @ParameterizedTest
    @CsvSource("bpmn/operaton, OPERATON", "bpmn/zeebe, ZEEBE")
    fun `the Operaton and Zeebe models pass the history time to live rule`(directory: String, engine: ProcessEngine) {
        BpmnValidator
            .fromClasspath(directory)
            .engine(engine)
            .withRules(BpmnRules.HISTORY_TIME_TO_LIVE)
            .validate()
            .assertNoViolations(BpmnRules.HISTORY_TIME_TO_LIVE.id)
    }

    @Test
    fun `of the Camunda 7 models only the one without an isExecutable attribute lacks a history time to live`() {
        val ruleId = BpmnRules.HISTORY_TIME_TO_LIVE.id
        val result = BpmnValidator
            .fromClasspath("bpmn/c7")
            .engine(ProcessEngine.CAMUNDA_7)
            .withRules(BpmnRules.HISTORY_TIME_TO_LIVE)
            .validate()
            .result()
        val reportedProcessIds = result.violations.filter { it.ruleId == ruleId }.map { it.processId }
        assertThat(reportedProcessIds).containsExactly("attributeAbsentProcess")
    }

    @Test
    fun `the history time to live rule with a maximum flags the Operaton models that keep their history longer`() {
        val rule = BpmnRules.historyTimeToLive(maxDays = 90)
        val result = BpmnValidator
            .fromClasspath("bpmn/operaton")
            .engine(ProcessEngine.OPERATON)
            .withRules(rule)
            .validate()
            .result()
        val reportedProcessIds = result.violations.filter { it.ruleId == rule.id }.map { it.processId }
        assertThat(reportedProcessIds).containsExactlyInAnyOrder(
            "bikeLeasing",
            "cancelBikeOrder",
            "membership",
            "welcomePackage",
        )
    }
}
