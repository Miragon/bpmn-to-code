package io.miragon.bpmn.architecture

import com.tngtech.archunit.lang.ArchRule
import com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes
import com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses
import io.miragon.bpmn.architecture.Packages.APPLICATION
import io.miragon.bpmn.architecture.Packages.OUTBOUND_ADAPTER
import io.miragon.bpmn.architecture.Packages.ROOT

/**
 * What a module may see of another one.
 */
object ModuleRules {

    private val callersUseTheFacade: ArchRule = noClasses()
        .should().dependOnClassesThat().resideInAnyPackage("$APPLICATION..", "$OUTBOUND_ADAPTER..")
        .because("other modules use core through its domain and its inbound adapters, the plugins")

    private val runtimeHasNoDependencies: ArchRule = classes()
        .that().resideInAPackage("$ROOT.runtime..")
        .should().onlyDependOnClassesThat().resideInAnyPackage(
            "$ROOT.runtime..",
            "java..",
            "kotlin..",
            "org.jetbrains.annotations..",
            "",
        )
        .because("the runtime is on the classpath of every generated API and brings nothing along")

    val all: List<GuardedRule> = listOf(
        GuardedRule(rule = callersUseTheFacade, modules = Modules.CALLERS, plantedViolation = "CallerBypassingTheFacade"),
        GuardedRule(rule = runtimeHasNoDependencies, modules = Modules.RUNTIME, plantedViolation = "RuntimeUsingATechnology"),
    )
}
