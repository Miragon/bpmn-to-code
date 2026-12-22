package io.miragon.bpmn.architecture

import com.tngtech.archunit.lang.ArchRule

/**
 * An architecture rule with the [modules] it holds for and a class under `src/violations` that breaks it.
 * [ArchitectureTest] checks both: that the modules meet the rule, and that the rule reports the [plantedViolation].
 */
data class GuardedRule(
    val rule: ArchRule,
    val modules: List<String>,
    val plantedViolation: String,
    val includesTests: Boolean = false,
) {

    override fun toString(): String = rule.description
}
