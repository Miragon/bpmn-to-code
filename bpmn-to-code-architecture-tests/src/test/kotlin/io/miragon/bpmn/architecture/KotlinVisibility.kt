package io.miragon.bpmn.architecture

import com.tngtech.archunit.core.domain.JavaClass
import kotlin.metadata.KmDeclarationContainer
import kotlin.metadata.Visibility
import kotlin.metadata.jvm.KotlinClassMetadata
import kotlin.metadata.jvm.Metadata
import kotlin.metadata.visibility

/**
 * `internal` is public in bytecode. The Kotlin compiler keeps it in the `@Metadata` annotation, which this object reads.
 */
object KotlinVisibility {

    fun publicDeclarationsOf(javaClass: JavaClass): List<String> = when (val metadata = metadataOf(javaClass)) {
        is KotlinClassMetadata.Class -> listOfNotNull(javaClass.simpleName.takeIf { metadata.kmClass.visibility == Visibility.PUBLIC })
        is KotlinClassMetadata.FileFacade -> publicDeclarationsOf(metadata.kmPackage)
        else -> emptyList()
    }

    private fun publicDeclarationsOf(container: KmDeclarationContainer): List<String> {
        val functions = container.functions.filter { it.visibility == Visibility.PUBLIC }.map { it.name }
        val properties = container.properties.filter { it.visibility == Visibility.PUBLIC }.map { it.name }
        return functions + properties
    }

    private fun metadataOf(javaClass: JavaClass): KotlinClassMetadata {
        val values = javaClass.getAnnotationOfType("kotlin.Metadata").properties
        return KotlinClassMetadata.readStrict(
            Metadata(
                kind = values["k"] as Int,
                metadataVersion = values["mv"] as IntArray,
                data1 = strings(values["d1"]),
                data2 = strings(values["d2"]),
                extraString = values["xs"] as String,
                packageName = values["pn"] as String,
                extraInt = values["xi"] as Int,
            ),
        )
    }

    private fun strings(value: Any?): Array<String> = (value as Array<*>).map { it as String }.toTypedArray()
}
