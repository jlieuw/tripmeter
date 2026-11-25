package io.github.jlieuw.tripmeter.engine

object HoldRepeat {
    const val TICK_MS = 100L

    fun firesOnTick(i: Int): Boolean = when {
        i <= 10 -> i % 4 == 0
        i <= 30 -> i % 2 == 0
        else -> true
    }
}
