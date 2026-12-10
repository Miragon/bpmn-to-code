package io.miragon.bpmn.adapter.outbound.engine

import io.miragon.bpmn.adapter.outbound.engine.dialect.CamundaDialect
import io.miragon.bpmn.adapter.outbound.engine.dialect.ZeebeDialect
import io.miragon.bpmn.domain.ProcessModel
import io.miragon.bpmn.domain.shared.FlowNodeDefinition
import io.miragon.bpmn.domain.shared.SubProcessKind
import io.miragon.bpmn.domain.shared.TaskImplementation
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

class AdHocSubProcessExtractionTest {

    private val underTest = ProcessModelReader(ZeebeDialect())

    private val model = underTest.read(ZEEBE_AD_HOC_SUB_PROCESS.toByteArray())

    @Test
    fun `an ad hoc sub-process is read as a sub-process that owns its activities`() {
        // when
        val subProcess = model.node("subProcess_handleDamageReport") as FlowNodeDefinition.Activity.SubProcess

        // then
        assertThat(subProcess.kind).isEqualTo(SubProcessKind.PLAIN)
        assertThat(subProcess.incoming).containsExactly("flow_damageReportedToHandleDamageReport")
        assertThat(subProcess.outgoing).containsExactly("flow_handleDamageReportToDamageReportHandled")
        assertThat(subProcess.flowNodes.mapNotNull { it.id })
            .containsExactlyInAnyOrder("serviceTask_checkBikeDamage", "userTask_assessDamage")
        assertThat(model.graph.parentIdOf("serviceTask_checkBikeDamage")).isEqualTo("subProcess_handleDamageReport")
    }

    @Test
    fun `the activities inside an ad hoc sub-process keep their job types`() {
        val checkBikeDamage = model.node("serviceTask_checkBikeDamage") as FlowNodeDefinition.Activity.Task
        val expected = TaskImplementation.JobWorker(jobType = "miravelo.checkBikeDamage")
        assertThat(checkBikeDamage.implementation).isEqualTo(expected)
    }

    @Test
    fun `a boundary event attached to an ad hoc sub-process resolves its host`() {
        // when
        val boundary = model.node("boundary_handlingLimitReached") as FlowNodeDefinition.Event
        val subProcess = model.node("subProcess_handleDamageReport") as FlowNodeDefinition.Activity.SubProcess

        // then
        assertThat(boundary.attachedToRef).isEqualTo("subProcess_handleDamageReport")
        assertThat(subProcess.boundaryEventRefs).containsExactly("boundary_handlingLimitReached")
    }

    @Test
    fun `an ad hoc sub-process on Camunda 7 owns its activities and their external-task topics`() {
        // given
        val camundaReader = ProcessModelReader(CamundaDialect(CAMUNDA_7_NAMESPACE))

        // when
        val camundaModel = camundaReader.read(CAMUNDA_AD_HOC_SUB_PROCESS.toByteArray())

        // then
        val subProcess = camundaModel.node("subProcess_handleDamageReport") as FlowNodeDefinition.Activity.SubProcess
        assertThat(subProcess.flowNodes.mapNotNull { it.id }).containsExactly("serviceTask_checkBikeDamage")
        val checkBikeDamage = camundaModel.node("serviceTask_checkBikeDamage") as FlowNodeDefinition.Activity.Task
        val expected = TaskImplementation.ExternalTask(topic = "miravelo.checkBikeDamage")
        assertThat(checkBikeDamage.implementation).isEqualTo(expected)
    }

    private fun ProcessModel.node(id: String): FlowNodeDefinition = allFlowNodes.single { it.id == id }

    private companion object {
        const val CAMUNDA_7_NAMESPACE = "http://camunda.org/schema/1.0/bpmn"

        val ZEEBE_AD_HOC_SUB_PROCESS = """
            <?xml version="1.0" encoding="UTF-8"?>
            <bpmn:definitions xmlns:bpmn="http://www.omg.org/spec/BPMN/20100524/MODEL"
                xmlns:zeebe="http://camunda.org/schema/zeebe/1.0"
                id="Definitions_AdHocSubProcess" targetNamespace="http://bpmn.io/schema/bpmn">
              <bpmn:process id="bikeDamageReport" isExecutable="true">
                <bpmn:startEvent id="startEvent_damageReported">
                  <bpmn:outgoing>flow_damageReportedToHandleDamageReport</bpmn:outgoing>
                </bpmn:startEvent>
                <bpmn:sequenceFlow id="flow_damageReportedToHandleDamageReport" sourceRef="startEvent_damageReported" targetRef="subProcess_handleDamageReport" />
                <bpmn:adHocSubProcess id="subProcess_handleDamageReport" name="Handle damage report">
                  <bpmn:incoming>flow_damageReportedToHandleDamageReport</bpmn:incoming>
                  <bpmn:outgoing>flow_handleDamageReportToDamageReportHandled</bpmn:outgoing>
                  <bpmn:serviceTask id="serviceTask_checkBikeDamage" name="Check bike damage">
                    <bpmn:extensionElements>
                      <zeebe:taskDefinition type="miravelo.checkBikeDamage" />
                    </bpmn:extensionElements>
                  </bpmn:serviceTask>
                  <bpmn:userTask id="userTask_assessDamage" name="Assess damage" />
                </bpmn:adHocSubProcess>
                <bpmn:sequenceFlow id="flow_handleDamageReportToDamageReportHandled" sourceRef="subProcess_handleDamageReport" targetRef="endEvent_damageReportHandled" />
                <bpmn:endEvent id="endEvent_damageReportHandled">
                  <bpmn:incoming>flow_handleDamageReportToDamageReportHandled</bpmn:incoming>
                </bpmn:endEvent>
                <bpmn:boundaryEvent id="boundary_handlingLimitReached" name="Handling limit reached" attachedToRef="subProcess_handleDamageReport">
                  <bpmn:errorEventDefinition id="errorEventDefinition_handlingLimitReached" />
                </bpmn:boundaryEvent>
              </bpmn:process>
            </bpmn:definitions>
        """.trimIndent()

        val CAMUNDA_AD_HOC_SUB_PROCESS = """
            <?xml version="1.0" encoding="UTF-8"?>
            <bpmn:definitions xmlns:bpmn="http://www.omg.org/spec/BPMN/20100524/MODEL"
                xmlns:camunda="http://camunda.org/schema/1.0/bpmn"
                id="Definitions_AdHocSubProcess" targetNamespace="http://bpmn.io/schema/bpmn">
              <bpmn:process id="bikeDamageReport" isExecutable="true">
                <bpmn:adHocSubProcess id="subProcess_handleDamageReport" name="Handle damage report">
                  <bpmn:serviceTask id="serviceTask_checkBikeDamage" name="Check bike damage" camunda:type="external" camunda:topic="miravelo.checkBikeDamage" />
                </bpmn:adHocSubProcess>
              </bpmn:process>
            </bpmn:definitions>
        """.trimIndent()
    }
}
