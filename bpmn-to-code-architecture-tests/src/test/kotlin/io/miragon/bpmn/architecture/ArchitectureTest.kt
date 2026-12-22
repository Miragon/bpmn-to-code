package io.miragon.bpmn.architecture

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.MethodSource

/**
 * Checks every [GuardedRule] twice: against the modules it guards, and against its planted violation. A rule that no
 * longer matches anything, for example after a package was renamed, fails the second check instead of passing silently.
 */
class ArchitectureTest {

    @ParameterizedTest(name = "{0}")
    @MethodSource("rules")
    fun `modules meet the rule`(guarded: GuardedRule) {
        guarded.rule.check(CompiledClasses.of(guarded.modules, guarded.includesTests))
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("rules")
    fun `rule reports its planted violation`(guarded: GuardedRule) {
        val report = guarded.rule.evaluate(CompiledClasses.violations).failureReport

        assertThat(report.details).anyMatch { it.contains(guarded.plantedViolation) }
    }

    private companion object {

        @JvmStatic
        fun rules(): List<GuardedRule> = HexagonRules.all + TechnologyRules.all + ModuleRules.all + NamingRules.all + CodingRules.all
    }
}
