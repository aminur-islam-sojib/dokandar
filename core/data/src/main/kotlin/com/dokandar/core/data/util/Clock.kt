package com.dokandar.core.data.util

import java.util.UUID

/** Injected so tests get predictable IDs. */
fun interface NewId {
    operator fun invoke(): String
}

object RandomId : NewId {
    override fun invoke(): String = UUID.randomUUID().toString()
}
