package io.miragon.bpmn.application.service

import io.miragon.bpmn.adapter.outbound.filesystem.FilesystemTarget
import io.miragon.bpmn.application.port.inbound.FirstUseCase

class ServiceTypedWithAnAdapterService(val adapter: FilesystemTarget) : FirstUseCase
