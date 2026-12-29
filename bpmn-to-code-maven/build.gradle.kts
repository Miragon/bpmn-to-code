plugins {
    `maven-publish`
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.mavenPluginDevelopment)
    alias(libs.plugins.mavenPublish)
    jacoco
}

group = "io.miragon"
version = property("projectVersion").toString()

val deps: Configuration by configurations.creating
val mavenDistribution: Configuration by configurations.creating

repositories {
    mavenCentral()
}

sourceSets {
    test {
        resources.srcDir(rootProject.file("shared"))
    }
}

dependencies {
    api(kotlin("stdlib"))
    api(libs.bpmnmodel)
    api(libs.bundles.codegen)
    api(libs.slf4jApi)
    api(libs.kotlinLogging)
    compileOnly(project(":bpmn-to-code-core"))
    compileOnly(libs.mavenCore)
    implementation(libs.mavenPluginApi)
    implementation(libs.mavenPluginAnnotations)
    testImplementation(project(":bpmn-to-code-core"))
    testImplementation(libs.mavenCore)
    testImplementation(libs.bundles.testing)
    testRuntimeOnly(libs.junitPlatformLauncher)
    mavenDistribution(
        variantOf(libs.mavenDistribution) {
            classifier("bin")
            artifactType("zip")
        },
    )
}

val mavenHome = layout.buildDirectory.dir("maven-distribution")

val unpackMaven by tasks.registering(Sync::class) {
    from({ mavenDistribution.map { zipTree(it) } })
    into(mavenHome)
}

tasks.named<Test>("test") {
    useJUnitPlatform()
    dependsOn(unpackMaven, "publishToMavenLocal")
    systemProperty("pluginVersion", version.toString())
    systemProperty("mavenHome", mavenHome.get().dir("apache-maven-${libs.versions.maven.get()}").asFile.path)
}

mavenPlugin {
    dependencies = deps
}

// Configure the jar task to include output from the core module.
tasks.jar {
    from(project(":bpmn-to-code-core").sourceSets.main.get().output)
}


mavenPublishing {

    publishToMavenCentral()
    if (project.hasProperty("signArtifacts")) signAllPublications()
    coordinates("io.miragon", "bpmn-to-code-maven", version.toString())

    // Configure the POM details.
    pom {
        name.set("bpmn-to-code-maven")
        description.set("Maven plugin that generates a type-safe API from BPMN models, and validates them")
        inceptionYear.set("2025")
        url.set("https://github.com/Miragon/bpmn-to-code")
        licenses {
            license {
                name.set("MIT License")
                url.set("https://opensource.org/licenses/MIT")
                distribution.set("https://opensource.org/licenses/MIT")
            }
        }
        developers {
            developer {
                id.set("emaarco")
                name.set("Marco Schaeck")
                url.set("https://github.com/emaarco")
                organization.set("Miragon")
                organizationUrl.set("https://miragon.io")
            }
        }
        scm {
            url.set("https://github.com/Miragon/bpmn-to-code")
            connection.set("scm:git:git://github.com/Miragon/bpmn-to-code.git")
            developerConnection.set("scm:git:ssh://git@github.com/Miragon/bpmn-to-code.git")
        }
    }
}
