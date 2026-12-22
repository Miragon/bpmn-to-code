package io.miragon.bpmn.architecture

import com.tngtech.archunit.core.domain.JavaClass
import com.tngtech.archunit.core.domain.JavaModifier
import com.tngtech.archunit.lang.ArchCondition
import com.tngtech.archunit.lang.ConditionEvents
import com.tngtech.archunit.lang.SimpleConditionEvent

/**
 * Conditions ArchUnit does not ship.
 */
object Conditions {

    fun implementExactlyOneInterfaceFrom(packageName: String): ArchCondition<JavaClass> = reporting("implement exactly one interface from $packageName") { javaClass ->
        val interfaces = javaClass.rawInterfaces.filter { it.isIn(packageName) }.map { it.simpleName }
        "implements $interfaces from $packageName".takeIf { interfaces.size != 1 }
    }

    fun useAtMostOneInterfaceFrom(packageName: String): ArchCondition<JavaClass> = reporting("use at most one interface from $packageName") { javaClass ->
        val interfaces = javaClass.directDependenciesFromSelf.map { it.targetClass }
            .filter { it.isIn(packageName) && it.isInterface }.map { it.simpleName }.toSet()
        "uses $interfaces from $packageName".takeIf { interfaces.size > 1 }
    }

    fun haveNoConstructorParameterFrom(packageName: String): ArchCondition<JavaClass> = reporting("have no constructor parameter from $packageName") { javaClass ->
        val types = javaClass.constructors.filterNot { JavaModifier.SYNTHETIC in it.modifiers }
            .flatMap { it.rawParameterTypes }.filter { it.isIn(packageName) }.map { it.simpleName }
        "takes $types from $packageName".takeIf { types.isNotEmpty() }
    }

    /**
     * Kotlin compiles the top-level functions and properties of `Foo.kt` to a class `FooKt` with the same source file.
     */
    fun declareOneTypeAndNothingElsePerFile(): ArchCondition<JavaClass> = object : ArchCondition<JavaClass>("be the only top-level declaration of their file") {

        private val classesByFile = mutableMapOf<String, MutableSet<JavaClass>>()

        override fun init(allObjectsToTest: Collection<JavaClass>) = classesByFile.clear()

        override fun check(item: JavaClass, events: ConditionEvents) {
            val fileName = item.source.flatMap { it.fileName }.orElseThrow()
            val module = item.source.get().uri.path.substringBefore("/build/")
            classesByFile.getOrPut("$module: ${item.packageName}/$fileName") { mutableSetOf() }.add(item)
        }

        override fun finish(events: ConditionEvents) {
            classesByFile.filterValues { it.size > 1 }.forEach { (file, classes) ->
                events.add(SimpleConditionEvent.violated(file, "$file declares ${classes.map { it.simpleName }.sorted()}"))
            }
        }
    }

    fun beInternalInKotlin(): ArchCondition<JavaClass> = reporting("be internal or private in Kotlin") { javaClass ->
        val publicDeclarations = KotlinVisibility.publicDeclarationsOf(javaClass)
        "declares $publicDeclarations as public".takeIf { publicDeclarations.isNotEmpty() }
    }

    fun haveATestOfTheirName(testNames: Set<String>): ArchCondition<JavaClass> = reporting("have a test of their name") { javaClass ->
        "has no ${javaClass.simpleName}Test".takeIf { "${javaClass.simpleName}Test" !in testNames }
    }

    private fun JavaClass.isIn(packageName: String): Boolean = "${this.packageName}.".startsWith("$packageName.")

    private fun reporting(description: String, violationOf: (JavaClass) -> String?): ArchCondition<JavaClass> = object : ArchCondition<JavaClass>(description) {
        override fun check(item: JavaClass, events: ConditionEvents) {
            violationOf(item)?.let { events.add(SimpleConditionEvent.violated(item, "${item.name} $it")) }
        }
    }
}
