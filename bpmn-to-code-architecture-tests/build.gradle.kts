import dev.detekt.gradle.Detekt

plugins {
    alias(libs.plugins.kotlin.jvm)
}

group = "io.miragon"

repositories {
    mavenCentral()
}

val violations: SourceSet = sourceSets.create("violations")

// Internal-only module: it holds the project-wide architecture guardrails, checked with ArchUnit on the compiled
// classes of every other module. It is not published and has no module on its classpath: the plugin and testing jars
// each carry a copy of core, so the classes are read from the build folders, one module at a time.
dependencies {
    testImplementation(libs.bundles.testing)
    testImplementation(libs.archunit)
    testImplementation(libs.kotlinMetadata)
    testRuntimeOnly(libs.junitPlatformLauncher)

    "violationsImplementation"(libs.bpmnmodel)
    "violationsImplementation"(libs.freemarker)
    "violationsImplementation"(libs.junit)
}

val detektViolations = tasks.withType<Detekt>().matching { it.name == "detektViolations" }
detektViolations.configureEach { ignoreFailures = true }
val detektReport = layout.buildDirectory.file("reports/detekt/violations.xml")

val analysedModules = rootProject.subprojects.filter { it != project }

tasks.named<Test>("test") {
    useJUnitPlatform()

    dependsOn(violations.classesTaskName, detektViolations)
    dependsOn(analysedModules.map { "${it.path}:testClasses" })
    inputs.files(analysedModules.map { fileTree(it.projectDir.resolve("build/classes")) })
        .withPathSensitivity(PathSensitivity.RELATIVE).withPropertyName("analysedClasses")
    inputs.files(violations.output.classesDirs)
        .withPathSensitivity(PathSensitivity.RELATIVE).withPropertyName("violations")
    inputs.file(detektReport).withPathSensitivity(PathSensitivity.NONE).withPropertyName("detektReport")
    systemProperty("repository.root", rootDir.absolutePath)
    systemProperty("detekt.report", detektReport.get().asFile.absolutePath)
    systemProperty("detekt.violations", file("src/violations/kotlin/io/miragon/bpmn/detekt").absolutePath)
}
