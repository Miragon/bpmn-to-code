package io.miragon.bpmn.adapter

import org.assertj.core.api.Assertions.assertThat
import org.gradle.testkit.runner.GradleRunner
import org.gradle.testkit.runner.TaskOutcome
import org.junit.jupiter.api.io.TempDir
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.MethodSource
import java.io.File

/**
 * Verifies the multi-module promise: a `common` module can expose typed wrappers over the runtime's
 * `ProcessId` / `MessageName` / `SequenceFlow` and both service modules can hand it their own generated identifiers
 * without duplicate-class or type-mismatch errors. This is the regression guard for the shared runtime artifact.
 * The consumer builds once with the Kotlin version this repo builds with and once with the oldest one it supports,
 * so a compiler bump cannot raise the Kotlin version consumers need without notice.
 */
class MultiModuleRuntimeSharingSmokeTest {

    private val pluginVersion: String = System.getProperty("pluginVersion")

    @ParameterizedTest(name = "consumer on Kotlin {0}")
    @MethodSource("consumerKotlinVersions")
    fun `common module wrapper accepts ProcessId from two independently generated service APIs`(
        kotlinVersion: String,
        @TempDir projectDir: File,
    ) {
        val commonDir = File(projectDir, "common").also { it.mkdirs() }
        val serviceADir = File(projectDir, "service-a").also { it.mkdirs() }
        val serviceBDir = File(projectDir, "service-b").also { it.mkdirs() }

        copyBpmnResource("zeebe/bike-leasing.bpmn", File(serviceADir, "src/main/resources/a.bpmn"))
        copyBpmnResource("zeebe/bike-leasing.bpmn", File(serviceBDir, "src/main/resources/b.bpmn"))

        File(projectDir, "settings.gradle.kts").writeText(
            """
            pluginManagement {
                repositories {
                    mavenLocal()
                    gradlePluginPortal()
                    mavenCentral()
                }
            }
            dependencyResolutionManagement {
                repositories {
                    mavenLocal()
                    mavenCentral()
                }
            }
            rootProject.name = "multi-module-smoke"
            include("common", "service-a", "service-b")
            """.trimIndent(),
        )

        File(projectDir, "build.gradle.kts").writeText(
            """
            plugins {
                kotlin("jvm") version "$kotlinVersion" apply false
            }
            """.trimIndent(),
        )

        File(commonDir, "build.gradle.kts").writeText(
            """
            plugins {
                kotlin("jvm")
            }
            dependencies {
                implementation("io.miragon:bpmn-to-code-runtime:$pluginVersion")
            }
            """.trimIndent(),
        )

        File(commonDir, "src/main/kotlin/com/acme/common/EngineGateway.kt").apply { parentFile.mkdirs() }.writeText(
            """
            package com.acme.common

            import io.miragon.bpmn.runtime.MessageName
            import io.miragon.bpmn.runtime.ProcessId
            import io.miragon.bpmn.runtime.SequenceFlow

            class EngineGateway {
                fun start(id: ProcessId): String = "started:" + id
                fun publish(msg: MessageName): String = "published:" + msg
                fun follow(flow: SequenceFlow<*>): String = "took:" + flow.id + "->" + flow.target.id
            }
            """.trimIndent(),
        )

        writeServiceModule(moduleDir = serviceADir, packagePath = "com.acme.service_a.bpmn", callerName = "UsesApiA")
        writeServiceModule(moduleDir = serviceBDir, packagePath = "com.acme.service_b.bpmn", callerName = "UsesApiB")

        val result = GradleRunner.create().withProjectDir(projectDir).withArguments("compileKotlin").build()

        assertThat(result.task(":common:compileKotlin")?.outcome).isIn(TaskOutcome.SUCCESS, TaskOutcome.UP_TO_DATE)
        assertThat(result.task(":service-a:compileKotlin")?.outcome).isEqualTo(TaskOutcome.SUCCESS)
        assertThat(result.task(":service-b:compileKotlin")?.outcome).isEqualTo(TaskOutcome.SUCCESS)
    }

    private fun writeServiceModule(moduleDir: File, packagePath: String, callerName: String) {
        File(moduleDir, "build.gradle.kts").writeText(
            """
            plugins {
                kotlin("jvm")
                id("io.miragon.bpmn-to-code-gradle") version "$pluginVersion"
            }
            dependencies {
                implementation(project(":common"))
            }
            val generatedSrc = layout.buildDirectory.dir("generated/bpmn")
            tasks.named<io.miragon.bpmn.adapter.GenerateBpmnModelsTask>("generateBpmnModelApi") {
                baseDir = projectDir.toString()
                filePattern = "src/main/resources/*.bpmn"
                outputFolderPath = generatedSrc.get().asFile.absolutePath
                packagePath = "$packagePath"
                outputLanguage = io.miragon.bpmn.domain.shared.OutputLanguage.KOTLIN
                processEngine = io.miragon.bpmn.domain.shared.ProcessEngine.ZEEBE
            }
            sourceSets.main { kotlin.srcDir(generatedSrc) }
            tasks.named("compileKotlin") { dependsOn("generateBpmnModelApi") }
            """.trimIndent(),
        )

        File(moduleDir, "src/main/kotlin/com/acme/$callerName.kt").apply { parentFile.mkdirs() }.writeText(
            """
            package com.acme

            import com.acme.common.EngineGateway
            import $packagePath.BikeLeasingProcessApi

            object $callerName {
                fun run(gateway: EngineGateway): String {
                    val edge = BikeLeasingProcessApi.FlowNodes.StartEventLeasingRequestReceived.next.serviceTaskValidateApplication.flow
                    return gateway.start(BikeLeasingProcessApi.PROCESS_ID) + gateway.follow(edge)
                }
            }
            """.trimIndent(),
        )
    }

    private fun copyBpmnResource(resourceName: String, destination: File) {
        val stream = requireNotNull(javaClass.classLoader.getResourceAsStream("bpmn/$resourceName"))
        destination.parentFile.mkdirs()
        destination.writeBytes(stream.readBytes())
    }

    companion object {
        @JvmStatic
        fun consumerKotlinVersions(): List<String> = listOf(
            System.getProperty("kotlinVersion"),
            System.getProperty("oldestSupportedKotlinVersion"),
        )
    }
}
