package io.miragon.bpmn.adapter.outbound.codegen

import freemarker.template.Configuration
import org.camunda.bpm.model.bpmn.Bpmn
import java.nio.file.Files
import java.nio.file.Path

internal class CodegenUsingTechnologies(val templates: Configuration) {

    fun read(path: Path) = Files.newInputStream(path).use { Bpmn.readModelFromStream(it) }
}
