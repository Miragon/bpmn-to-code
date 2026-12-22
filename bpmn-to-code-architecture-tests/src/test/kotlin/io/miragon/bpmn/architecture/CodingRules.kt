package io.miragon.bpmn.architecture

import com.tngtech.archunit.base.DescribedPredicate
import com.tngtech.archunit.core.domain.JavaAnnotation
import com.tngtech.archunit.core.domain.JavaModifier
import com.tngtech.archunit.lang.ArchRule
import com.tngtech.archunit.lang.CompositeArchRule
import com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes
import com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses
import com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noMethods
import io.miragon.bpmn.architecture.Conditions.declareOneTypeAndNothingElsePerFile
import io.miragon.bpmn.architecture.Conditions.haveATestOfTheirName
import io.miragon.bpmn.architecture.Packages.VALIDATION_RULES

/**
 * Guidelines for every module, whatever layer the code is in.
 */
object CodingRules {

    private val skipsATest = DescribedPredicate.describe<JavaAnnotation<*>>("a JUnit annotation that skips the test") {
        it.rawType.name.startsWith("org.junit.jupiter.api.Disabled") ||
            it.rawType.name.startsWith("org.junit.jupiter.api.condition.Disabled")
    }

    private val coreTestNames: Set<String> by lazy {
        CompiledClasses.of(Modules.CORE, includesTests = true).map { it.simpleName }.toSet()
    }

    private val oneTypePerFile: ArchRule = classes()
        .that().areTopLevelClasses()
        .should(declareOneTypeAndNothingElsePerFile())
        .because("a reader finds a type by its file name: move further types and functions into the type or a file of their own")

    private val noOutputToTheConsole: ArchRule = noClasses()
        .should().accessField(System::class.java, "out")
        .because("only the command-line tool writes to the console: log through kotlin-logging")

    private val noDisabledTests: ArchRule = CompositeArchRule
        .of(noClasses().should().beAnnotatedWith(skipsATest))
        .and(noMethods().should().beAnnotatedWith(skipsATest))
        .because("a skipped test hides broken behaviour: fix the behaviour or delete the test")

    private val validationRulesAreTested: ArchRule by lazy {
        classes()
            .that().resideInAPackage("$VALIDATION_RULES..").and().haveSimpleNameEndingWith("Rule")
            .and().doNotHaveModifier(JavaModifier.ABSTRACT)
            .should(haveATestOfTheirName(coreTestNames))
            .because("users see every violation a rule reports")
    }

    val all: List<GuardedRule> = listOf(
        GuardedRule(rule = oneTypePerFile, modules = Modules.SHIPPED, plantedViolation = "TwoTypes.kt", includesTests = true),
        GuardedRule(rule = oneTypePerFile, modules = Modules.SHIPPED, plantedViolation = "TypeWithFunction.kt", includesTests = true),
        GuardedRule(rule = noOutputToTheConsole, modules = Modules.SHIPPED - Modules.CLI, plantedViolation = "ConsoleWriter"),
        GuardedRule(rule = noDisabledTests, modules = Modules.SHIPPED, plantedViolation = "DisabledClass", includesTests = true),
        GuardedRule(rule = noDisabledTests, modules = Modules.SHIPPED, plantedViolation = "disabledMethod", includesTests = true),
        GuardedRule(rule = validationRulesAreTested, modules = Modules.CORE, plantedViolation = "UntestedRule"),
    )
}
