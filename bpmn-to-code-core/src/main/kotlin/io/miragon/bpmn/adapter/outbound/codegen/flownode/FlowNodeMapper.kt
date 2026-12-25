package io.miragon.bpmn.adapter.outbound.codegen.flownode

import io.miragon.bpmn.adapter.outbound.codegen.definitions.SharedDefinitionType
import io.miragon.bpmn.adapter.outbound.codegen.definitions.SharedDefinitionType.ERRORS
import io.miragon.bpmn.adapter.outbound.codegen.definitions.SharedDefinitionType.ESCALATIONS
import io.miragon.bpmn.adapter.outbound.codegen.definitions.SharedDefinitionType.MESSAGES
import io.miragon.bpmn.adapter.outbound.codegen.definitions.SharedDefinitionType.PROCESS_VARIABLES
import io.miragon.bpmn.adapter.outbound.codegen.definitions.SharedDefinitionType.SERVICE_TASKS
import io.miragon.bpmn.adapter.outbound.codegen.definitions.SharedDefinitionType.SIGNALS
import io.miragon.bpmn.adapter.outbound.codegen.flow.FlowGraph.FlowEdge
import io.miragon.bpmn.adapter.outbound.codegen.flow.FlowGraph.FlowGraphNode
import io.miragon.bpmn.adapter.outbound.codegen.flow.FlowGraph.MappingFacet
import io.miragon.bpmn.adapter.outbound.codegen.flow.FlowGraph.MultiInstanceFacet
import io.miragon.bpmn.adapter.outbound.codegen.flow.FlowGraph.SequenceFlowEdge
import io.miragon.bpmn.adapter.outbound.codegen.flow.FlowGraph.SharedValue
import io.miragon.bpmn.adapter.outbound.codegen.flow.FlowGraph.SuccessorEdge
import io.miragon.bpmn.adapter.outbound.codegen.flow.FlowGraph.VariableFacet
import io.miragon.bpmn.adapter.outbound.codegen.flownode.FlowNodeModel.Flow
import io.miragon.bpmn.adapter.outbound.codegen.flownode.FlowNodeModel.Mapping
import io.miragon.bpmn.adapter.outbound.codegen.flownode.FlowNodeModel.MultiInstance
import io.miragon.bpmn.adapter.outbound.codegen.flownode.FlowNodeModel.Successor
import io.miragon.bpmn.adapter.outbound.codegen.flownode.FlowNodeModel.Timer
import io.miragon.bpmn.adapter.outbound.codegen.flownode.FlowNodeModel.Variable

/**
 * Turns a node of the flow graph into the [FlowNodeModel] every language renders. What differs per language is how a
 * value or a name is written, which [syntax] decides.
 */
internal class FlowNodeMapper(private val syntax: FlowNodeSyntax) {

    fun map(node: FlowGraphNode): FlowNodeModel {
        val facets = node.facets
        val name = syntax.nodeName(FlowEdge(propertyName = node.propertyName, objectName = node.objectName))
        return FlowNodeModel(
            type = name.type,
            property = name.property,
            interfaces = syntax.interfacesOf(node),
            elementId = syntax.literal(node.id),
            elementType = syntax.enumMember(node.elementType),
            eventType = node.eventType?.let { syntax.enumMember(it) },
            name = literalOrNull(node.name),
            jobType = facets.jobType?.let { constantOrLiteral(SERVICE_TASKS, it) },
            calledProcess = literalOrNull(facets.calledProcessId),
            timer = facets.timer?.let { Timer(type = syntax.enumMember(it.type.name), expression = syntax.literal(it.expression)) },
            multiInstance = facets.multiInstance?.let { multiInstanceOf(it) },
            message = facets.message?.let { sharedName(MESSAGES, it) },
            correlationKey = facets.correlationKey?.let { syntax.literal(it) },
            signal = facets.signal?.let { sharedName(SIGNALS, it) },
            error = facets.error?.let { syntax.sharedNameAndCode(ERRORS, it) },
            escalation = facets.escalation?.let { syntax.sharedNameAndCode(ESCALATIONS, it) },
            attachedTo = facets.attachedTo?.let { syntax.nodeName(it) },
            interrupting = facets.isInterrupting,
            throwsCompensation = facets.throwsCompensation,
            variables = facets.variables.map { variableOf(it) },
            inputs = facets.inputs.map { mappingOf(it) },
            outputs = facets.outputs.map { mappingOf(it) },
            successors = node.successors.map { successorOf(it) },
            interiorStarts = node.interiorStarts.map { syntax.nodeName(it) },
        )
    }

    private fun literalOrNull(value: String?): String? = value?.let { syntax.literal(it) }

    private fun constantOrLiteral(type: SharedDefinitionType, sharedValue: SharedValue<String>): String {
        val constant = sharedValue.constant ?: return syntax.literal(sharedValue.value)
        return syntax.sharedReference(type, constant.name)
    }

    private fun sharedName(type: SharedDefinitionType, sharedValue: SharedValue<String>): SharedName = SharedName(
        reference = sharedValue.constant?.let { syntax.sharedReference(type, it.name) },
        literal = syntax.literal(sharedValue.value),
    )

    private fun multiInstanceOf(multiInstance: MultiInstanceFacet): MultiInstance = MultiInstance(
        type = syntax.enumMember(if (multiInstance.sequential) "SEQUENTIAL" else "PARALLEL"),
        inputCollection = literalOrNull(multiInstance.inputCollection),
        inputElement = literalOrNull(multiInstance.inputElement),
        outputCollection = literalOrNull(multiInstance.outputCollection),
        outputElement = literalOrNull(multiInstance.outputElement),
    )

    private fun variableOf(variable: VariableFacet): Variable = Variable(
        name = syntax.variableName(variable),
        subtype = variable.subtype.simpleName,
        nameConstant = syntax.sharedReference(PROCESS_VARIABLES, variable.constantName),
    )

    private fun mappingOf(mapping: MappingFacet): Mapping = Mapping(
        name = syntax.mappingName(mapping),
        target = syntax.literal(mapping.target),
        source = literalOrNull(mapping.source),
        sourceExpression = literalOrNull(mapping.sourceExpression),
    )

    private fun successorOf(successor: SuccessorEdge): Successor = Successor(
        target = syntax.nodeName(successor.target),
        type = successorTypeOf(successor),
        flows = sequenceFlowsOf(successor).map { flowOf(it) },
    )

    private fun successorTypeOf(successor: SuccessorEdge): String = when (successor) {
        is SuccessorEdge.ViaSequenceFlows -> "SequenceFlows"
        is SuccessorEdge.AttachedBoundaryEvent -> "AttachedBoundaryEvent"
        is SuccessorEdge.AssociatedCompensationHandler -> "AssociatedCompensationHandler"
    }

    private fun sequenceFlowsOf(successor: SuccessorEdge): List<SequenceFlowEdge> = when (successor) {
        is SuccessorEdge.ViaSequenceFlows -> successor.flows
        is SuccessorEdge.AttachedBoundaryEvent -> emptyList()
        is SuccessorEdge.AssociatedCompensationHandler -> emptyList()
    }

    private fun flowOf(flow: SequenceFlowEdge): Flow = Flow(
        id = syntax.literal(flow.id),
        name = literalOrNull(flow.name),
        conditionExpression = literalOrNull(flow.conditionExpression),
        defaultFlow = flow.isDefault,
    )
}
