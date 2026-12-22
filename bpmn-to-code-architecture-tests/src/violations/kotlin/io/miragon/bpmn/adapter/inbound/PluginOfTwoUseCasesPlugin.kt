package io.miragon.bpmn.adapter.inbound

import io.miragon.bpmn.application.port.inbound.FirstUseCase
import io.miragon.bpmn.application.port.inbound.SecondUseCase

class PluginOfTwoUseCasesPlugin(val first: FirstUseCase, val second: SecondUseCase)
