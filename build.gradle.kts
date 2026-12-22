import dev.detekt.gradle.extensions.DetektExtension
import info.solidsoft.gradle.pitest.PitestPluginExtension
import org.gradle.testing.jacoco.tasks.JacocoCoverageVerification
import org.gradle.testing.jacoco.tasks.JacocoReport
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.dsl.KotlinJvmProjectExtension
import org.jetbrains.kotlin.gradle.dsl.KotlinVersion
import org.jetbrains.kotlin.gradle.dsl.abi.ExperimentalAbiValidation
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile

plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.mavenPublish) apply false
    alias(libs.plugins.detekt) apply false
    alias(libs.plugins.ktlint) apply false
    alias(libs.plugins.pitest) apply false
}

val pitestCoreVersion = libs.versions.pitestCore.get()
val pitestJunit5Version = libs.versions.pitestJunit5.get()

// What users compile against. The dump under `<module>/api` changes only together with that API.
val modulesWithPublicApi = setOf("bpmn-to-code-core", "bpmn-to-code-gradle", "bpmn-to-code-runtime", "bpmn-to-code-testing")

allprojects {
    repositories {
        mavenCentral()
        gradlePluginPortal()
    }
}

subprojects {

    apply(plugin = "dev.detekt")
    apply(plugin = "io.github.usefulness.ktlint-gradle-plugin")

    configure<DetektExtension> {
        config.setFrom("$rootDir/config/detekt/detekt.yml")
        buildUponDefaultConfig = true
    }

    tasks.matching { it.name == "check" }.configureEach {
        dependsOn("detektMain", "detektTest")
    }

    // Consumers on Kotlin 2.3 or newer must be able to read the published jars, whichever compiler builds them.
    // A Kotlin compiler reads metadata up to one release ahead, so the jars carry Kotlin 2.4 metadata and depend on
    // a 2.4 stdlib. MultiModuleRuntimeSharingSmokeTest compiles a consumer on Kotlin 2.3 to guard this.
    tasks.withType<KotlinCompile>().configureEach {
        compilerOptions {
            jvmTarget = JvmTarget.JVM_21
            apiVersion = KotlinVersion.KOTLIN_2_4
            languageVersion = KotlinVersion.KOTLIN_2_4
        }
    }

    plugins.withId("org.jetbrains.kotlin.jvm") {
        configure<KotlinJvmProjectExtension> {
            coreLibrariesVersion = "2.4.21"
        }
    }

    val moduleName = name
    if (moduleName in modulesWithPublicApi) {
        plugins.withId("org.jetbrains.kotlin.jvm") {
            configure<KotlinJvmProjectExtension> {
                @OptIn(ExperimentalAbiValidation::class)
                abiValidation {
                    // users see core only through its domain, which custom validation rules are written against
                    if (moduleName == "bpmn-to-code-core") filters.include.byNames.add("io.miragon.bpmn.domain.**")
                }
            }
            tasks.matching { it.name == "check" }.configureEach { dependsOn("checkKotlinAbi") }
        }
    }

    tasks.withType<JavaCompile>().configureEach {
        sourceCompatibility = "21"
        targetCompatibility = "21"
    }

    plugins.withId("jacoco") {
        tasks.withType<Test>().configureEach {
            finalizedBy(tasks.named("jacocoTestReport"))
        }

        tasks.withType<JacocoReport>().configureEach {
            dependsOn(tasks.withType<Test>())
            reports {
                xml.required.set(true)
                html.required.set(true)
            }
        }

        tasks.withType<JacocoCoverageVerification>().configureEach {
            dependsOn(tasks.withType<AbstractCompile>())
            violationRules {
                rule {
                    element = "CLASS"
                    limit {
                        counter = "LINE"
                        value = "COVEREDRATIO"
                        minimum = "0.75".toBigDecimal()
                    }
                }
            }
        }
    }

    plugins.withId("info.solidsoft.pitest") {
        configure<PitestPluginExtension> {
            pitestVersion.set(pitestCoreVersion)
            junit5PluginVersion.set(pitestJunit5Version)

            targetClasses.set(listOf("io.miragon.*"))
            outputFormats.set(listOf("HTML", "XML"))
            timestampedReports.set(false)
            threads.set(Runtime.getRuntime().availableProcessors())
            avoidCallsTo.set(
                listOf(
                    "kotlin.jvm.internal.Intrinsics",
                    "kotlin.io.CloseableKt",
                    "io.github.oshai.kotlinlogging",
                    "java.util.logging",
                    "org.slf4j",
                    "org.apache.log4j",
                    "org.apache.commons.logging",
                ),
            )

            excludedClasses.set(
                listOf(
                    $$"*$DefaultImpls",
                    $$"*$Companion",
                    $$"*$WhenMappings",
                    $$$"*$$serializer",
                    $$$"*$$inlined$*",
                    "io.miragon.bpmn.domain.shared.*",
                    "io.miragon.bpmn.domain.validation.model.*",
                    "io.miragon.bpmn.application.port.*",
                ),
            )
        }
    }
}
