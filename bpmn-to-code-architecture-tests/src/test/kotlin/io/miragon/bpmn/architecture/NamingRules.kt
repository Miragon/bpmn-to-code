package io.miragon.bpmn.architecture

import com.tngtech.archunit.lang.ArchRule
import com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes
import io.miragon.bpmn.architecture.Packages.INBOUND_ADAPTER
import io.miragon.bpmn.architecture.Packages.INBOUND_PORT
import io.miragon.bpmn.architecture.Packages.OUTBOUND_PORT
import io.miragon.bpmn.architecture.Packages.SERVICE

/**
 * The name a class carries in its layer. Outbound adapters are left out: they hold mappers, loaders, syntaxes and
 * more, so a list of suffixes would only grow.
 */
object NamingRules {

    private val inboundPorts = topLevelClassesOf(INBOUND_PORT, "UseCase", "Query")
        .because("an inbound port is a use case that changes something or a query that reads")

    private val outboundPorts = topLevelClassesOf(OUTBOUND_PORT, "Port", "Repository")
        .because("an outbound port is a port, or a repository when it stands for persistence")

    private val services = topLevelClassesOf(SERVICE, "Service")
        .because("a service orchestrates one use case")

    private val inboundAdapters = topLevelClassesOf(INBOUND_ADAPTER, "Plugin")
        .because("an inbound adapter is the entry point other modules plug into")

    val all: List<GuardedRule> = listOf(
        GuardedRule(rule = inboundPorts, modules = Modules.CORE, plantedViolation = "ConcretePort"),
        GuardedRule(rule = outboundPorts, modules = Modules.CORE, plantedViolation = "MisnamedOutbound"),
        GuardedRule(rule = services, modules = Modules.CORE, plantedViolation = "MisnamedOrchestrator"),
        GuardedRule(rule = inboundAdapters, modules = Modules.CORE, plantedViolation = "MisnamedEntryPoint"),
    )

    private fun topLevelClassesOf(packageName: String, vararg suffixes: String): ArchRule = classes()
        .that().resideInAPackage("$packageName..").and().areTopLevelClasses()
        .should().haveNameMatching(".*(${suffixes.joinToString("|")})")
}
