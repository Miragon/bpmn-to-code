package io.miragon.bpmn.domain.shared

/**
 * [conditionLanguage] is the `language` of a script condition (`groovy`, `javascript`, …); it stays `null` for the
 * expression the engine evaluates natively (JUEL on Camunda 7 / Operaton, FEEL on Zeebe).
 */
data class SequenceFlowDefinition(
    val id: String?,
    val sourceRef: String,
    val targetRef: String,
    val flowName: String? = null,
    val conditionExpression: String? = null,
    val conditionLanguage: String? = null,
    val isDefault: Boolean = false,
)
