package io.miragon.bpmn.architecture

/**
 * The packages of core the rules refer to.
 */
object Packages {

    const val ROOT = "io.miragon.bpmn"
    const val DOMAIN = "$ROOT.domain"
    const val APPLICATION = "$ROOT.application"
    const val SERVICE = "$APPLICATION.service"
    const val PORT = "$APPLICATION.port"
    const val INBOUND_PORT = "$PORT.inbound"
    const val OUTBOUND_PORT = "$PORT.outbound"
    const val ADAPTER = "$ROOT.adapter"
    const val INBOUND_ADAPTER = "$ADAPTER.inbound"
    const val OUTBOUND_ADAPTER = "$ADAPTER.outbound"
    const val CODEGEN = "$OUTBOUND_ADAPTER.codegen"
    const val VALIDATION_RULES = "$DOMAIN.validation.rules"
}
