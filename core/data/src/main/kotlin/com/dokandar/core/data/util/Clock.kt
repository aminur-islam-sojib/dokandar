package com.dokandar.core.data.util

import java.util.UUID

/** Injected so tests control time; createdAt drives same-day ordering (R-P4). */
fun interface NowMillis {
    operator fun invoke(): Long
}

/** Injected so tests get predictable IDs. */
fun interface NewId {
    operator fun invoke(): String
}

object SystemNow : NowMillis {
    override fun invoke(): Long = System.currentTimeMillis()
}

object RandomId : NewId {
    override fun invoke(): String = UUID.randomUUID().toString()
}
