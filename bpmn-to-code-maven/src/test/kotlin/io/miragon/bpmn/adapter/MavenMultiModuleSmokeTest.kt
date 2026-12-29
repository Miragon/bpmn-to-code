package io.miragon.bpmn.adapter

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Runs a real Maven on a build with several modules. Which modules a goal runs in is decided by Maven from the plugin
 * descriptor, so executing a mojo directly cannot show it.
 */
class MavenMultiModuleSmokeTest {

    @TempDir
    lateinit var projectDir: File

    private val pluginVersion: String = System.getProperty("pluginVersion")
    private val pluginCoordinates = "io.miragon:bpmn-to-code-maven:$pluginVersion"

    @ParameterizedTest
    @ValueSource(strings = ["generate-bpmn-api", "validate-bpmn"])
    fun `direct call fails before it skips a configured module`(goal: String) {
        writeParentPom("leasing", "rental")
        writeServiceModule("leasing")
        writeServiceModule("rental")

        val build = runMaven("-pl", "leasing,rental", "bpmn-to-code:$goal")

        assertThat(build.exitCode).describedAs(build.output).isNotZero()
        assertThat(build.output)
            .contains("runs only in 'leasing' and would skip these modules that declare bpmn-to-code-maven: rental.")
            .contains("Call the goal once per module with -pl <module>, or bind it to the generate-sources phase.")
        assertThat(generatedApi("leasing")).doesNotExist()
    }

    @Test
    fun `direct call fails when the modules inherit the plugin from a parent that does not run`() {
        writeParentPom("leasing", "rental", build = pluginDeclaration("inherited"))
        writeModulePom(name = "leasing")
        writeModulePom(name = "rental")

        val build = runMaven("-pl", "leasing,rental", "bpmn-to-code:generate-bpmn-api")

        assertThat(build.exitCode).describedAs(build.output).isNotZero()
        assertThat(build.output).contains("runs only in 'leasing' and would skip these modules that declare bpmn-to-code-maven: rental.")
    }

    @Test
    fun `direct call from a root that only manages the plugin names every module declaring it`() {
        writeParentPom("common", "leasing", "rental", build = "<pluginManagement>${pluginDeclaration("managed")}</pluginManagement>")
        writeModulePom(name = "common")
        writeServiceModule("leasing")
        writeServiceModule("rental")

        val build = runMaven("bpmn-to-code:generate-bpmn-api")

        assertThat(build.exitCode).describedAs(build.output).isNotZero()
        assertThat(build.output).contains("runs only in 'root' and would skip these modules that declare bpmn-to-code-maven: leasing, rental.")
    }

    @Test
    fun `direct call runs in a root whose modules only inherit its plugin`() {
        writeParentPom("leasing", "rental", build = pluginDeclaration("root"))
        writeModulePom(name = "leasing")
        writeModulePom(name = "rental")
        copyBpmn(module = ".", bpmn = "zeebe/bike-leasing.bpmn")

        val build = runMaven("bpmn-to-code:generate-bpmn-api")

        assertThat(build.exitCode).describedAs(build.output).isZero()
        assertThat(File(projectDir, "target/generated/com/example/root/BikeLeasingProcessApi.java")).exists()
    }

    @Test
    fun `direct call from the root with all parameters on the command line covers the whole build`() {
        writeParentPom("leasing", "rental")
        writeServiceModule("leasing")
        writeServiceModule(name = "rental", bpmn = "zeebe/cancel-bike-order.bpmn")

        val build = runMaven(
            "$pluginCoordinates:generate-bpmn-api",
            "-DbaseDir=.",
            "-DfilePattern=*/src/main/resources/*.bpmn",
            "-DprocessEngine=ZEEBE",
            "-DoutputFolderPath=target/generated",
            "-DpackagePath=com.example",
            "-DoutputLanguage=JAVA",
        )

        assertThat(build.exitCode).describedAs(build.output).isZero()
        assertThat(build.output).contains("BPMN models generated successfully (2 models)")
    }

    @Test
    fun `direct call runs in a single selected module`() {
        writeParentPom("leasing", "rental")
        writeServiceModule("leasing")
        writeServiceModule("rental")

        val build = runMaven("-pl", "rental", "bpmn-to-code:generate-bpmn-api")

        assertThat(build.exitCode).describedAs(build.output).isZero()
        assertThat(generatedApi("rental")).exists()
        assertThat(generatedApi("leasing")).doesNotExist()
    }

    @Test
    fun `direct call runs in a folder without a POM`() {
        copyBpmn(module = ".", bpmn = "zeebe/bike-leasing.bpmn")

        val build = runMaven(
            "$pluginCoordinates:validate-bpmn",
            "-DbaseDir=.",
            "-DfilePattern=src/main/resources/*.bpmn",
            "-DprocessEngine=ZEEBE",
        )

        assertThat(build.exitCode).describedAs(build.output).isZero()
        assertThat(build.output).contains("BPMN validation passed")
    }

    @Test
    fun `execution bound to a phase runs in every module`() {
        writeParentPom("leasing", "rental")
        writeServiceModule("leasing")
        writeServiceModule("rental")

        val build = runMaven("generate-sources")

        assertThat(build.exitCode).describedAs(build.output).isZero()
        assertThat(generatedApi("leasing")).exists()
        assertThat(generatedApi("rental")).exists()
    }

    private fun generatedApi(module: String) = File(projectDir, "$module/target/generated/com/example/$module/BikeLeasingProcessApi.java")

    private fun writeParentPom(vararg modules: String, build: String = "") {
        File(projectDir, "pom.xml").writeText(
            """
            <project xmlns="http://maven.apache.org/POM/4.0.0">
                <modelVersion>4.0.0</modelVersion>
                <groupId>com.example</groupId>
                <artifactId>root</artifactId>
                <version>1</version>
                <packaging>pom</packaging>
                <modules>${modules.joinToString("") { "<module>$it</module>" }}</modules>
                <build>$build</build>
            </project>
            """.trimIndent(),
        )
    }

    private fun writeServiceModule(name: String, bpmn: String = "zeebe/bike-leasing.bpmn") {
        writeModulePom(name = name, build = pluginDeclaration(name))
        copyBpmn(module = name, bpmn = bpmn)
    }

    private fun writeModulePom(name: String, build: String = "") {
        File(projectDir, "$name/pom.xml").apply { parentFile.mkdirs() }.writeText(
            """
            <project xmlns="http://maven.apache.org/POM/4.0.0">
                <modelVersion>4.0.0</modelVersion>
                <parent>
                    <groupId>com.example</groupId>
                    <artifactId>root</artifactId>
                    <version>1</version>
                </parent>
                <artifactId>$name</artifactId>
                <build>$build</build>
            </project>
            """.trimIndent(),
        )
    }

    private fun pluginDeclaration(packageName: String): String =
        """
            <plugins>
                <plugin>
                    <groupId>io.miragon</groupId>
                    <artifactId>bpmn-to-code-maven</artifactId>
                    <version>$pluginVersion</version>
                    <executions>
                        <execution>
                            <phase>generate-sources</phase>
                            <goals><goal>generate-bpmn-api</goal></goals>
                        </execution>
                    </executions>
                    <configuration>${relativeConfiguration(packageName)}</configuration>
                </plugin>
            </plugins>
        """.trimIndent()

    private fun relativeConfiguration(packageName: String): String =
        """
            <baseDir>.</baseDir>
            <filePattern>src/main/resources/*.bpmn</filePattern>
            <outputFolderPath>target/generated</outputFolderPath>
            <packagePath>com.example.$packageName</packagePath>
            <outputLanguage>JAVA</outputLanguage>
            <processEngine>ZEEBE</processEngine>
        """.trimIndent()

    private fun copyBpmn(module: String, bpmn: String) {
        val stream = requireNotNull(javaClass.classLoader.getResourceAsStream("bpmn/$bpmn"))
        val destination = File(projectDir, "$module/src/main/resources/bike-leasing.bpmn").apply { parentFile.mkdirs() }
        stream.use { destination.writeBytes(it.readBytes()) }
    }

    private fun runMaven(vararg arguments: String): MavenBuild {
        val outputFile = File(projectDir, "maven.log")
        val maven = File(System.getProperty("mavenHome"), "bin/mvn").path
        val process = ProcessBuilder(maven, "--batch-mode", "--no-transfer-progress", *arguments)
            .directory(projectDir)
            .redirectErrorStream(true)
            .redirectOutput(outputFile)
            .apply { environment()["JAVA_HOME"] = System.getProperty("java.home") }
            .start()
        val finished = process.waitFor(5, TimeUnit.MINUTES)
        if (!finished) process.destroyForcibly().waitFor()
        check(finished) { "Maven did not finish:\n${outputFile.readText()}" }
        return MavenBuild(exitCode = process.exitValue(), output = outputFile.readText())
    }

    private data class MavenBuild(val exitCode: Int, val output: String)
}
