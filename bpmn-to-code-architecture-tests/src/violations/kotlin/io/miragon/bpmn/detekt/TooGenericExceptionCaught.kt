package io.miragon.bpmn.detekt

class TooGenericExceptionCaught {

    fun parse(text: String): Int = try {
        text.toInt()
    } catch (e: Exception) {
        throw IllegalArgumentException(text, e)
    }
}
