package io.miragon.bpmn.architecture

import com.tngtech.archunit.core.domain.JavaClasses
import com.tngtech.archunit.core.importer.ClassFileImporter
import java.nio.file.Files
import java.nio.file.Path

/**
 * The compiled classes of the other modules, read from their build folders.
 */
object CompiledClasses {

    private val repositoryRoot = Path.of(System.getProperty("repository.root"))

    val violations: JavaClasses by lazy { read(listOf(classFolder(module = "bpmn-to-code-architecture-tests", language = "kotlin", sourceSet = "violations"))) }

    fun of(modules: List<String>, includesTests: Boolean): JavaClasses {
        val sourceSets = if (includesTests) listOf("main", "test") else listOf("main")
        return read(modules.flatMap { module -> sourceSets.flatMap { foldersOf(module, it) } })
    }

    private fun foldersOf(module: String, sourceSet: String): List<Path> {
        val folders = listOf("kotlin", "java").map { classFolder(module = module, language = it, sourceSet = sourceSet) }.filter(Files::exists)
        check(folders.isNotEmpty()) { "no compiled classes of $module ($sourceSet)" }
        return folders
    }

    private fun classFolder(module: String, language: String, sourceSet: String): Path = repositoryRoot.resolve("$module/build/classes/$language/$sourceSet")

    private fun read(folders: List<Path>): JavaClasses = ClassFileImporter().importPaths(folders)
}
