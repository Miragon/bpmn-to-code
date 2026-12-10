package io.miragon.bpmn.adapter.outbound.engine.xml

import org.camunda.bpm.model.bpmn.Bpmn
import org.camunda.bpm.model.bpmn.impl.BpmnModelConstants.BPMN20_NS
import org.camunda.bpm.model.bpmn.impl.BpmnModelInstanceImpl
import org.camunda.bpm.model.bpmn.impl.instance.SubProcessImpl
import org.camunda.bpm.model.bpmn.instance.SubProcess
import org.camunda.bpm.model.xml.ModelBuilder
import org.camunda.bpm.model.xml.impl.ModelImpl
import org.camunda.bpm.model.xml.impl.instance.ModelTypeInstanceContext
import org.camunda.bpm.model.xml.instance.DomDocument
import org.camunda.bpm.model.xml.type.ModelElementTypeBuilder.ModelTypeInstanceProvider

/**
 * Camunda's BPMN model, supplemented with the BPMN 2.0 elements it lacks. Camunda reads an element it has no type
 * for as a bare `ModelElementInstance`, so every cast to a flow node fails, for the element itself as well as for the
 * sequence flows and boundary events that point at it. A missing element gets its type in [doRegisterTypes].
 *
 * The only one so far is `bpmn:adHocSubProcess`: a [SubProcess], as BPMN 2.0 defines it, whose flow elements form a
 * scope like those of an embedded sub-process.
 *
 * Building a second model rebinds the static attributes and child collections of Camunda's `*Impl` classes to this
 * model. Camunda resolves types through each instance's own model, so models built on `Bpmn.INSTANCE` still read the
 * same, but only reads through [BpmnDocumentParser] are tested.
 */
internal object SupplementedBpmnModel : Bpmn() {

    private const val AD_HOC_SUB_PROCESS = "adHocSubProcess"

    fun newModelInstance(document: DomDocument): BpmnModelInstanceImpl = BpmnModelInstanceImpl(bpmnModel as ModelImpl, bpmnModelBuilder, document)

    override fun doRegisterTypes(bpmnModelBuilder: ModelBuilder) {
        super.doRegisterTypes(bpmnModelBuilder)
        bpmnModelBuilder.defineType(AdHocSubProcess::class.java, AD_HOC_SUB_PROCESS)
            .namespaceUri(BPMN20_NS)
            .extendsType(SubProcess::class.java)
            .instanceProvider(ModelTypeInstanceProvider<AdHocSubProcess> { context -> AdHocSubProcessImpl(context) })
            .build()
    }

    private interface AdHocSubProcess : SubProcess

    private class AdHocSubProcessImpl(context: ModelTypeInstanceContext) :
        SubProcessImpl(context),
        AdHocSubProcess
}
