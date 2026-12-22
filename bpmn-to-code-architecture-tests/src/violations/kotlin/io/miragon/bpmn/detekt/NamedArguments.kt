package io.miragon.bpmn.detekt

class NamedArguments {

    fun call(): Int = sum(1, 2, 3)

    private fun sum(first: Int, second: Int, third: Int): Int = first + second + third
}
