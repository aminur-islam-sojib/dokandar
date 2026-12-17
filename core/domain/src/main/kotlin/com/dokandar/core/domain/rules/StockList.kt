package com.dokandar.core.domain.rules

import com.dokandar.core.domain.model.Product
import com.dokandar.core.domain.model.ProductStock

/** US-20 search: the name contains the query, in any case, with Bangla or English digits. */
fun matchesProduct(name: String, query: String): Boolean {
    val q = asciiDigits(query.trim()).lowercase()
    return q.isEmpty() || asciiDigits(name).lowercase().contains(q)
}

/** S13: the products matching [query], by name (then ID, so equal names keep a stable order). */
fun stockList(products: List<ProductStock>, query: String = ""): List<ProductStock> = products
    .filter { matchesProduct(it.product.name, query) }
    .sortedWith(compareBy({ it.product.name.trim().lowercase() }, { it.product.id }))

/**
 * US-17: another product already has this name (trimmed, any case) and unit. S14 warns but still saves.
 * [exceptId] is the product being edited.
 */
fun isDuplicateProduct(products: List<Product>, name: String, unitId: String?, exceptId: String? = null): Boolean {
    val key = name.trim().lowercase()
    if (key.isEmpty() || unitId == null) return false
    return products.any { it.id != exceptId && it.unitId == unitId && it.name.trim().lowercase() == key }
}

/** Which S14 opening-stock field an error belongs to. */
enum class OpeningField { QTY, COST }

/** S14's optional opening stock, read from the two text fields. */
sealed interface OpeningStock {
    /** Both fields empty: the product starts with no stock. */
    data object None : OpeningStock

    /** Saved as the product's first stock-in. */
    data class Ok(val qtyMilli: Long, val totalCost: Long) : OpeningStock

    data class Error(val field: OpeningField, val error: InputError) : OpeningStock
}

/**
 * US-17: opening stock is optional, but a quantity needs its total cost (above zero, as for any stock-in,
 * US-18) and a cost needs a quantity. Quantities keep 3 decimals (R-S5); amounts follow R-M1 and R-L1.
 */
fun parseOpeningStock(qty: String, cost: String): OpeningStock {
    val noQty = qty.isBlank()
    val money = parseMoney(cost)
    if (noQty && money == MoneyParse.Empty) return OpeningStock.None
    if (noQty) return OpeningStock.Error(OpeningField.QTY, InputError.QTY_INVALID)
    val milli = when (val q = parseQuantity(qty)) {
        is QtyParse.Error -> return OpeningStock.Error(OpeningField.QTY, q.error)
        is QtyParse.Ok -> q.milli
    }
    return when (money) {
        MoneyParse.Empty -> OpeningStock.Error(OpeningField.COST, InputError.COST_MISSING)

        is MoneyParse.Error -> OpeningStock.Error(OpeningField.COST, money.error)

        is MoneyParse.Ok -> if (money.paisa == 0L) {
            OpeningStock.Error(OpeningField.COST, InputError.AMOUNT_ZERO)
        } else {
            OpeningStock.Ok(milli, money.paisa)
        }
    }
}
