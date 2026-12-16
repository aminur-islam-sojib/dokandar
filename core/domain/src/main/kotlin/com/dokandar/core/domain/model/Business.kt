package com.dokandar.core.domain.model

/** The shop (F21). Name and phone come from S02; the rest from the shop profile (S17). */
data class Business(
    val id: String,
    val name: String,
    val phone: String? = null,
    val address: String? = null,
    /** bKash / Nagad number printed on receipts and PDFs. */
    val paymentNumber: String? = null,
    val logoPath: String? = null,
)
