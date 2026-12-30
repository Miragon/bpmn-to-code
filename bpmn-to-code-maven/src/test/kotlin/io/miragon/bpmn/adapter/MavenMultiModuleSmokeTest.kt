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

    @ParameterizedTest
    @ValueSource(strings = ["generate-bpmn-api", "validate-bpmn"])
    fun `direct call runs in the first module and warns about the skipped one`(goal: String) {
        writeParentPom("leasing", "rental")
        writeServiceModule("leasing")
        writeServiceModule("rental")

        val build = runMaven("-pl", "leasing,rental", "bpmn-to-code:$goal")

        assertThat(build.exitCode).describedAs(build.output).isZero()
        assertThat(build.output).contains(
            "[WARNING] This direct call runs only in 'leasing'. Not processed: rental. " +
                "Call the goal once per module with -pl <module>, or bind it to the generate-sources phase.",
        )
        assertThat(generatedApi("rental")).doesNotExist()
    }

    @Test
    fun `warning names only modules that have the plugin`() {
        writeParentPom("leasing", "common", "rental")
        writeServiceModule("leasing")
        writeModulePom(name = "common")
        writeServiceModule("rental")

        val build = runMaven("-pl", "leasing,common,rental", "bpmn-to-code:validate-bpmn")

        assertThat(build.exitCode).describedAs(build.output).isZero()
        assertThat(build.output).contains("This direct call runs only in 'leasing'. Not processed: rental.")
    }

    @Test
    fun `direct call runs in a single selected module`() {
        writeParentPom("leasing", "rental")
        writeServiceModule("leasing")
        writeServiceModule("rental")

        val build = runMaven("-pl", "rental", "bpmn-to-code:generate-bpmn-api")

        assertThat(build.exitCode).describedAs(build.output).isZero()
        assertThat(build.output).doesNotContain(SKIP_WARNING)
        assertThat(generatedApi("rental")).exists()
        assertThat(generatedApi("leasing")).doesNotExist()
    }

    @Test
    fun `direct call runs in a folder without a POM`() {
        copyBpmn(module = ".")

        val build = runMaven(
            "io.miragon:bpmn-to-code-maven:$pluginVersion:validate-bpmn",
            "-DbaseDir=.",
            "-DfilePattern=src/main/resources/*.bpmn",
            "-DprocessEngine=ZEEBE",
        )

        assertThat(build.exitCode).describedAs(build.output).isZero()
        assertThat(build.output).contains("BPMN validation passed").doesNotContain(SKIP_WARNING)
    }

    @Test
    fun `execution bound to a phase runs in every module`() {
        writeParentPom("leasing", "rental")
        writeServiceModule("leasing")
        writeServiceModule("rental")

        val build = runMaven("generate-sources")

        assertThat(build.exitCode).describedAs(build.output).isZero()
        assertThat(build.output).doesNotContain(SKIP_WARNING)
        assertThat(generatedApi("leasing")).exists()
        assertThat(generatedApi("rental")).exists()
    }

    private fun generatedApi(module: String) = File(projectDir, "$module/target/generated/com/example/$module/BikeLeasingProcessApi.java")

    private fun writeParentPom(vararg modules: String) {
        File(projectDir, "pom.xml").writeText(
            """
            <project xmlns="http://maven.apache.org/POM/4.0.0">
                <modelVersion>4.0.0</modelVersion>
                <groupId>com.example</groupId>
                <artifactId>root</artifactId>
                <version>1</version>
                <packaging>pom</packaging>
                <modules>${modules.joinToString("") { "<module>$it</module>" }}</modules>
            </project>
            """.trimIndent(),
        )
    }

    private fun writeServiceModule(name: String) {
        writeModulePom(name = name, build = pluginDeclaration(name))
        copyBpmn(module = name)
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

    private fun copyBpmn(module: String) {
        val stream = requireNotNull(javaClass.classLoader.getResourceAsStream("bpmn/zeebe/bike-leasing.bpmn"))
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

    private companion object {
        const val SKIP_WARNING = "This direct call runs only in"
    }
}
