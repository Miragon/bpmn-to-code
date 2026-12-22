package io.miragon.bpmn.architecture

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.MethodSource
import java.nio.file.Path
import kotlin.io.path.listDirectoryEntries
import kotlin.io.path.nameWithoutExtension
import kotlin.io.path.readText

/**
 * Checks that detekt still reports what `config/detekt/detekt.yml` forbids. Every file in the `detekt` package of
 * `src/violations` is named after the rule it breaks; the task `detektViolations` has run on them with the real config.
 */
class DetektConfigTest {

    @ParameterizedTest
    @MethodSource("rules")
    fun `rule reports its planted violation`(rule: String) {
        val findingsInFile = report.substringAfter("/detekt/$rule.kt", "").substringBefore("</file>")

        assertThat(findingsInFile).contains("source=\"detekt.$rule\"")
    }

    private companion object {

        val report = Path.of(System.getProperty("detekt.report")).readText()

        @JvmStatic
        fun rules(): List<String> = Path.of(System.getProperty("detekt.violations")).listDirectoryEntries("*.kt").map { it.nameWithoutExtension }
    }
}
