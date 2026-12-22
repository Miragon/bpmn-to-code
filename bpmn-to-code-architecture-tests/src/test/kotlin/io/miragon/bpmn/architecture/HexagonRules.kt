package io.miragon.bpmn.architecture

import com.tngtech.archunit.core.domain.JavaClass.Predicates.resideInAPackage
import com.tngtech.archunit.core.domain.JavaClass.Predicates.simpleNameStartingWith
import com.tngtech.archunit.lang.ArchRule
import com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes
import com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses
import com.tngtech.archunit.library.Architectures.layeredArchitecture
import com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices
import io.miragon.bpmn.architecture.Conditions.haveNoConstructorParameterFrom
import io.miragon.bpmn.architecture.Conditions.implementExactlyOneInterfaceFrom
import io.miragon.bpmn.architecture.Conditions.useAtMostOneInterfaceFrom
import io.miragon.bpmn.architecture.Packages.ADAPTER
import io.miragon.bpmn.architecture.Packages.APPLICATION
import io.miragon.bpmn.architecture.Packages.DOMAIN
import io.miragon.bpmn.architecture.Packages.INBOUND_ADAPTER
import io.miragon.bpmn.architecture.Packages.INBOUND_PORT
import io.miragon.bpmn.architecture.Packages.OUTBOUND_ADAPTER
import io.miragon.bpmn.architecture.Packages.OUTBOUND_PORT
import io.miragon.bpmn.architecture.Packages.PORT
import io.miragon.bpmn.architecture.Packages.ROOT
import io.miragon.bpmn.architecture.Packages.SERVICE
import io.miragon.bpmn.architecture.Packages.VALIDATION_RULES

/**
 * The hexagon of core: who may use whom, and how services and plugins are wired without a DI framework.
 */
object HexagonRules {

    private val layers: ArchRule = layeredArchitecture()
        .consideringOnlyDependenciesInLayers()
        .layer("Domain").definedBy("$DOMAIN..")
        .layer("In-Ports").definedBy("$INBOUND_PORT..")
        .layer("Out-Ports").definedBy("$OUTBOUND_PORT..")
        .layer("Application").definedBy("$SERVICE..")
        .layer("In-Adapters").definedBy("$INBOUND_ADAPTER..")
        .layer("Out-Adapters").definedBy("$OUTBOUND_ADAPTER..")
        .whereLayer("Domain").mayNotAccessAnyLayer()
        .whereLayer("In-Ports").mayOnlyAccessLayers("Domain")
        .whereLayer("Out-Ports").mayOnlyAccessLayers("Domain")
        .whereLayer("Application").mayOnlyAccessLayers("Domain", "In-Ports", "Out-Ports", "Out-Adapters")
        .whereLayer("In-Adapters").mayOnlyAccessLayers("Domain", "In-Ports", "Application")
        .whereLayer("Out-Adapters").mayOnlyAccessLayers("Domain", "Out-Ports")
        .because("dependencies point inward: reach another layer through its port")

    private val domainIsTechnologyNeutral: ArchRule = classes()
        .that().resideInAPackage("$DOMAIN..")
        .should().onlyDependOnClassesThat().resideInAnyPackage(
            "$DOMAIN..",
            "java..",
            "javax.xml.datatype..",
            "kotlin..",
            "org.jetbrains.annotations..",
            "io.github.oshai..",
            "",
        )
        .because("the domain knows the language and the logging facade: keep every other technology in an adapter")

    private val portsAreInterfaces: ArchRule = classes()
        .that().resideInAPackage("$PORT..").and().areTopLevelClasses()
        .should().beInterfaces()
        .because("a port is implemented on the other side: by a service or by an outbound adapter")

    private val servicesAreIndependent: ArchRule = noClasses()
        .that().resideInAPackage("$SERVICE..")
        .should().dependOnClassesThat().resideInAPackage("$SERVICE..")
        .because("services do not call each other: move what they share into the domain or behind a port")

    private val servicesImplementOnePort: ArchRule = classes()
        .that().resideInAPackage("$SERVICE..").and().areTopLevelClasses()
        .should(implementExactlyOneInterfaceFrom(INBOUND_PORT))
        .because("a service is one use case: split it, or add the use case it implements")

    private val servicesAreWiredWithPorts: ArchRule = classes()
        .that().resideInAPackage("$SERVICE..")
        .should(haveNoConstructorParameterFrom(OUTBOUND_ADAPTER))
        .because("an adapter appears in a service only as default value: type the parameter as the port")

    private val pluginsAreWiredWithPorts: ArchRule = classes()
        .that().resideInAPackage("$INBOUND_ADAPTER..")
        .should(haveNoConstructorParameterFrom(SERVICE))
        .because("a service appears in a plugin only as default value: type the parameter as the inbound port")

    private val pluginsOfferOneUseCase: ArchRule = classes()
        .that().resideInAPackage("$INBOUND_ADAPTER..")
        .should(useAtMostOneInterfaceFrom(INBOUND_PORT))
        .because("a plugin offers one use case: split it into one plugin per inbound port")

    private val applicationHoldsServicesAndPorts: ArchRule = classes()
        .that().resideInAPackage("$APPLICATION..")
        .should().resideInAnyPackage("$SERVICE..", "$PORT..")
        .because("the application layer has no other packages: move the class to one of them or into the domain")

    private val adaptersAreInboundOrOutbound: ArchRule = classes()
        .that().resideInAPackage("$ADAPTER..")
        .should().resideInAnyPackage("$INBOUND_ADAPTER..", "$OUTBOUND_ADAPTER..")
        .because("an adapter drives core or is driven by it: move the class to one of the two packages")

    private val packagesAreFreeOfCycles: ArchRule = slices()
        .matching("$ROOT.(**)")
        .should().beFreeOfCycles()
        .ignoreDependency(simpleNameStartingWith("BuiltInRules"), resideInAPackage("$VALIDATION_RULES.."))
        .because(
            "packages in a cycle can only be read and changed together: move the shared type to the package both build on. " +
                "BuiltInRules lists the rules next to the interfaces they implement, and both packages are public API",
        )

    val all: List<GuardedRule> = listOf(
        GuardedRule(rule = layers, modules = Modules.CORE, plantedViolation = "DomainUsingAnAdapter"),
        GuardedRule(rule = domainIsTechnologyNeutral, modules = Modules.CORE, plantedViolation = "DomainUsingATechnology"),
        GuardedRule(rule = portsAreInterfaces, modules = Modules.CORE, plantedViolation = "ConcretePort"),
        GuardedRule(rule = servicesAreIndependent, modules = Modules.CORE, plantedViolation = "ServiceUsingAService"),
        GuardedRule(rule = servicesImplementOnePort, modules = Modules.CORE, plantedViolation = "ServiceUsingAService"),
        GuardedRule(rule = servicesAreWiredWithPorts, modules = Modules.CORE, plantedViolation = "ServiceTypedWithAnAdapterService"),
        GuardedRule(rule = pluginsAreWiredWithPorts, modules = Modules.CORE, plantedViolation = "PluginTypedWithAServicePlugin"),
        GuardedRule(rule = pluginsOfferOneUseCase, modules = Modules.CORE, plantedViolation = "PluginOfTwoUseCasesPlugin"),
        GuardedRule(rule = applicationHoldsServicesAndPorts, modules = Modules.CORE, plantedViolation = "MisplacedApplicationClass"),
        GuardedRule(rule = adaptersAreInboundOrOutbound, modules = Modules.CORE, plantedViolation = "MisplacedAdapterClass"),
        GuardedRule(rule = packagesAreFreeOfCycles, modules = Modules.CORE, plantedViolation = "CycleStart"),
    )
}
