package io.miragon.bpmn.architecture

import com.tngtech.archunit.lang.ArchRule
import com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes
import com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses
import com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices
import io.miragon.bpmn.architecture.Conditions.beInternalInKotlin
import io.miragon.bpmn.architecture.Packages.CODEGEN
import io.miragon.bpmn.architecture.Packages.OUTBOUND_ADAPTER

/**
 * The outbound adapters of core: each technology and each output language stays in one place.
 */
object TechnologyRules {

    private val adaptersAreIndependent: ArchRule = slices()
        .matching("$OUTBOUND_ADAPTER.(*)..").namingSlices("adapter $1")
        .should().notDependOnEachOther()
        .because("BPMN reading, code generation and the file system change independently: share through the domain")

    private val languagesAreIndependent: ArchRule = slices()
        .matching("$CODEGEN.builder.(*)..").namingSlices("language $1")
        .should().notDependOnEachOther()
        .because("an output language is added or removed on its own: move what two of them share out of their packages")

    private val adaptersAreInternal: ArchRule = classes()
        .that().resideInAPackage("$OUTBOUND_ADAPTER..").and().areTopLevelClasses()
        .should(beInternalInKotlin())
        .because("core's jars are on the classpath of users: what they can see becomes hard to change")

    private val camundaStaysInTheEngineAdapter: ArchRule = noClasses()
        .that().resideOutsideOfPackage("$OUTBOUND_ADAPTER.engine..")
        .should().dependOnClassesThat().resideInAPackage("org.camunda..")
        .because("only the engine adapter reads BPMN: map Camunda's model types to the domain there")

    private val onlyTheSupplementedModelUsesBpmn: ArchRule = noClasses()
        .that().doNotHaveSimpleName("SupplementedBpmnModel")
        .should().dependOnClassesThat().haveFullyQualifiedName("org.camunda.bpm.model.bpmn.Bpmn")
        .because("BpmnDocumentParser rejects DOCTYPE declarations and knows the ad hoc sub-process: read BPMN through it")

    private val freemarkerStaysInRendering: ArchRule = noClasses()
        .that().resideOutsideOfPackage("$CODEGEN.rendering..")
        .should().dependOnClassesThat().resideInAPackage("freemarker..")
        .because("only the template renderer knows FreeMarker: hand it a model")

    private val filesStayInTheFilesystemAdapter: ArchRule = noClasses()
        .that().resideOutsideOfPackage("$OUTBOUND_ADAPTER.filesystem..")
        .should().dependOnClassesThat().haveFullyQualifiedName("java.nio.file.Files")
        .because("the in-memory use cases must not touch the disk: read and write through a port")

    val all: List<GuardedRule> = listOf(
        GuardedRule(rule = adaptersAreIndependent, modules = Modules.CORE, plantedViolation = "EngineUsingTheFilesystem"),
        GuardedRule(rule = languagesAreIndependent, modules = Modules.CORE, plantedViolation = "JvmUsingCSharp"),
        GuardedRule(rule = adaptersAreInternal, modules = Modules.CORE, plantedViolation = "PublicOutboundAdapter"),
        GuardedRule(rule = adaptersAreInternal, modules = Modules.CORE, plantedViolation = "publicTopLevelFunction"),
        GuardedRule(rule = camundaStaysInTheEngineAdapter, modules = Modules.CORE, plantedViolation = "CodegenUsingTechnologies"),
        GuardedRule(rule = onlyTheSupplementedModelUsesBpmn, modules = Modules.CORE, plantedViolation = "CodegenUsingTechnologies"),
        GuardedRule(rule = freemarkerStaysInRendering, modules = Modules.CORE, plantedViolation = "CodegenUsingTechnologies"),
        GuardedRule(rule = filesStayInTheFilesystemAdapter, modules = Modules.CORE, plantedViolation = "CodegenUsingTechnologies"),
    )
}
