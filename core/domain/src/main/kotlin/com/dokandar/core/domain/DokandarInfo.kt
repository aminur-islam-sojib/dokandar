package com.dokandar.core.domain

/**
 * :core:domain is pure Kotlin: models, rules (R-…), use cases, repository
 * interfaces and BnFormat arrive in task M1.1. No Android imports here.
 */
object DokandarInfo {
    /** One taka is 100 paisa. All money in the app is Long paisa (R-M1). */
    const val PAISA_PER_TAKA: Long = 100
}
