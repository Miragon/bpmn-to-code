package io.miragon.bpmn.architecture

/**
 * The modules the rules hold for, by folder name.
 */
object Modules {

    val CORE = listOf("bpmn-to-code-core")
    val RUNTIME = listOf("bpmn-to-code-runtime")
    val CLI = listOf("bpmn-to-code-cli")

    /**
     * The modules that call core.
     */
    val CALLERS = listOf(
        "bpmn-to-code-gradle",
        "bpmn-to-code-maven",
        "bpmn-to-code-web",
        "bpmn-to-code-testing",
    ) + CLI

    val SHIPPED = CORE + RUNTIME + CALLERS
}
