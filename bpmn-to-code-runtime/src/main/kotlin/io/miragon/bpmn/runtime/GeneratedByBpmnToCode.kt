package io.miragon.bpmn.runtime

/**
 * Marks a type bpmn-to-code generated: every top-level Process API and shared definition type carries it, so static
 * analysis and architecture tests can exclude exactly the generated code, e.g. in ArchUnit
 * `annotatedWith(GeneratedByBpmnToCode::class.java)`. Nested types are matched through their outermost type.
 *
 * It is kept in the bytecode, so tools that read classes see it, and its name contains `Generated`, so JaCoCo leaves
 * the annotated types out of its coverage report. JaCoCo still counts their nested types.
 */
@Retention(AnnotationRetention.RUNTIME)
@Target(AnnotationTarget.CLASS)
annotation class GeneratedByBpmnToCode
