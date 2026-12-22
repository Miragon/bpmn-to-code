package io.miragon.bpmn.detekt

class ThrowsCount {

    fun threeThrows(text: String): Int {
        try {
            return text.toInt()
        } catch (e: NumberFormatException) {
            throw IllegalArgumentException(text, e)
        } catch (e: NullPointerException) {
            throw IllegalArgumentException(text, e)
        } catch (e: SecurityException) {
            throw IllegalArgumentException(text, e)
        }
    }
}
