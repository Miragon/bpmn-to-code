package io.miragon.bpmn.domain.shared

/**
 * [conditionLanguage] is the `language` of a script condition (`groovy`, `javascript`, …); it stays `null` for the
 * expression the engine evaluates natively (JUEL on Camunda 7 / Operaton, FEEL on Zeebe). [extensions] carries the
 * flow's `bpmn:extensionElements`, such as a `camunda:executionListener` on its `take` event.
 */
data class SequenceFlowDefinition(
    val id: String?,
    val sourceRef: String,
    val targetRef: String,
    val flowName: String? = null,
    val conditionExpression: String? = null,
    val conditionLanguage: String? = null,
    val isDefault: Boolean = false,
    val extensions: List<EngineExtension> = emptyList(),
) {
    val hasCondition: Boolean get() = conditionExpression != null
}
