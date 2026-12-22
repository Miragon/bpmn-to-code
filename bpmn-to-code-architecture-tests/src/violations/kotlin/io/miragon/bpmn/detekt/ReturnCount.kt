package io.miragon.bpmn.detekt

class ReturnCount {

    fun fiveReturns(value: Int): Int {
        if (value == 0) return 0
        if (value == 1) return 1
        if (value == 2) return 2
        if (value == 3) return 3
        return value
    }
}
