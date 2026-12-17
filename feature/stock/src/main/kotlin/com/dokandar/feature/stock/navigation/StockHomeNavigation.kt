package com.dokandar.feature.stock.navigation

import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import com.dokandar.core.domain.model.MoveDirection
import com.dokandar.feature.stock.ledger.ProductLedgerRoute
import com.dokandar.feature.stock.move.StockMoveFormRoute
import com.dokandar.feature.stock.product.DeletedProduct
import com.dokandar.feature.stock.product.ProductFormRoute
import com.dokandar.feature.stock.ui.StockHomeRoute
import kotlinx.serialization.Serializable

@Serializable
data object StockHome

/** S14. [productId] opens a product for editing; without it the form adds one. */
@Serializable
data class ProductForm(val productId: String? = null)

/** S15. */
@Serializable
data class ProductLedger(val productId: String)

/** S16. [moveId] opens a move for editing; [direction] is a MoveDirection name for a new one. */
@Serializable
data class StockMoveForm(val productId: String, val moveId: String? = null, val direction: String? = null)

/** S14 → S13 after a product delete, for আনডু. */
private const val DELETED_PRODUCT_ID = "deleted_product_id"
private const val DELETED_PRODUCT_NAME = "deleted_product_name"

/** S16 → S15 after a move delete, for আনডু. */
private const val DELETED_MOVE = "deleted_move"

/** S13 → S15 → S16, and S14 for adding (then S15) or editing (then back). */
fun NavGraphBuilder.stockHome(navController: NavHostController) {
    composable<StockHome> { entry ->
        val handle = entry.savedStateHandle
        val deletedId by handle.getStateFlow<String?>(DELETED_PRODUCT_ID, null).collectAsStateWithLifecycle()
        StockHomeRoute(
            onAddProduct = { navController.navigate(ProductForm()) },
            onProductClick = { navController.navigate(ProductLedger(it)) },
            deletedProduct = deletedId?.let { DeletedProduct(it, handle[DELETED_PRODUCT_NAME] ?: "") },
            onConsumeDeletedProduct = {
                handle[DELETED_PRODUCT_ID] = null
                handle[DELETED_PRODUCT_NAME] = null
            },
        )
    }
    composable<ProductForm> { entry ->
        val editing = entry.toRoute<ProductForm>().productId != null
        ProductFormRoute(
            onClose = navController::popBackStack,
            onFinish = { id ->
                if (editing) {
                    navController.popBackStack()
                } else {
                    navController.navigate(ProductLedger(id)) { popUpTo<ProductForm> { inclusive = true } }
                }
            },
            onDelete = { deleted ->
                runCatching { navController.getBackStackEntry<StockHome>() }.getOrNull()?.savedStateHandle?.apply {
                    set(DELETED_PRODUCT_NAME, deleted.name)
                    set(DELETED_PRODUCT_ID, deleted.id)
                }
                navController.popBackStack<StockHome>(inclusive = false)
            },
        )
    }
    composable<ProductLedger> { entry ->
        val handle = entry.savedStateHandle
        val deletedMove by handle.getStateFlow<String?>(DELETED_MOVE, null).collectAsStateWithLifecycle()
        ProductLedgerRoute(
            onBack = navController::popBackStack,
            onEdit = { navController.navigate(ProductForm(productId = it)) },
            onAddMove = { id, stockIn ->
                val direction = if (stockIn) MoveDirection.IN else MoveDirection.OUT
                navController.navigate(StockMoveForm(id, direction = direction.name))
            },
            onOpenMove = { id, move -> navController.navigate(StockMoveForm(id, moveId = move)) },
            deletedMove = deletedMove,
            onConsumeDeletedMove = { handle[DELETED_MOVE] = null },
        )
    }
    composable<StockMoveForm> {
        StockMoveFormRoute(
            onBack = navController::popBackStack,
            onFinish = { navController.popBackStack() },
            onDelete = { id ->
                navController.previousBackStackEntry?.savedStateHandle?.set(DELETED_MOVE, id)
                navController.popBackStack()
            },
        )
    }
}
