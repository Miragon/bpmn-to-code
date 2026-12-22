package io.miragon.bpmn.detekt

class NestedBlockDepth {

    fun fourLevels(values: List<Int>): Int {
        var result = 0
        for (value in values) {
            if (value > 0) {
                while (result < value) {
                    if (value > 1) {
                        result += value
                    }
                }
            }
        }
        return result
    }
}
