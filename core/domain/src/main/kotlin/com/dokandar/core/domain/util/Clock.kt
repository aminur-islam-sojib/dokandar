package com.dokandar.core.domain.util

/** Injected so tests control time: createdAt drives same-day ordering (R-P4), and list rows show "৫ মিনিট আগে". */
fun interface NowMillis {
    operator fun invoke(): Long
}

object SystemNow : NowMillis {
    override fun invoke(): Long = System.currentTimeMillis()
}
