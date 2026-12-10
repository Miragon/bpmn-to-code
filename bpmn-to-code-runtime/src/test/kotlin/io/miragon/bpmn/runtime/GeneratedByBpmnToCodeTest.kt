package io.miragon.bpmn.runtime

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import io.miragon.bpmn.runtime.example.BikeLeasingProcessApi as JavaBikeLeasingProcessApi
import io.miragon.bpmn.runtime.path.example.BikeLeasingProcessApi as KotlinBikeLeasingProcessApi

/**
 * Tools that read bytecode (ArchUnit, JaCoCo) recognise generated code by [GeneratedByBpmnToCode], so the generated
 * types must carry it after compilation, in Kotlin and in Java.
 */
class GeneratedByBpmnToCodeTest {

    @Test
    fun `generated kotlin and java process apis carry the annotation at runtime`() {
        val generatedTypes = listOf(KotlinBikeLeasingProcessApi::class.java, JavaBikeLeasingProcessApi::class.java)

        assertThat(generatedTypes).allMatch { it.isAnnotationPresent(GeneratedByBpmnToCode::class.java) }
    }
}
