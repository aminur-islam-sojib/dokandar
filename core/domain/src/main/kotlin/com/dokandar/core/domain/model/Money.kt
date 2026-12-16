package com.dokandar.core.domain.model

/**
 * R-M1: money is whole paisa in a Long everywhere (৳12.50 = 1250). Never Double or Float.
 * [Money] wraps it where a signature would otherwise be an anonymous Long.
 */
@JvmInline
value class Money(val paisa: Long) {
    operator fun plus(o: Money) = Money(paisa + o.paisa)

    operator fun minus(o: Money) = Money(paisa - o.paisa)

    operator fun unaryMinus() = Money(-paisa)

    companion object {
        val ZERO = Money(0)

        fun taka(taka: Long, paisa: Long = 0) = Money(taka * PAISA_PER_TAKA + paisa)
    }
}

const val PAISA_PER_TAKA: Long = 100

/** R-S5: quantities are whole thousandths of a unit (2.5 কেজি = 2500). */
const val MILLI_PER_UNIT: Long = 1000
