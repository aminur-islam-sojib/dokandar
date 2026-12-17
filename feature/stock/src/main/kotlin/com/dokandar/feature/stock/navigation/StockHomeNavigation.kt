package com.dokandar.feature.stock.navigation

import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import com.dokandar.feature.stock.product.ProductFormRoute
import com.dokandar.feature.stock.ui.StockHomeRoute
import kotlinx.serialization.Serializable

@Serializable
data object StockHome

/** S14. [productId] opens a product for editing; without it the form adds one. */
@Serializable
data class ProductForm(val productId: String? = null)

/**
 * S13 and S14. Until S15 (M5.2) exists, tapping a product opens it in S14 for editing,
 * and saving goes back to S13.
 */
fun NavGraphBuilder.stockHome(navController: NavHostController) {
    composable<StockHome> {
        StockHomeRoute(
            onAddProduct = { navController.navigate(ProductForm()) },
            onProductClick = { navController.navigate(ProductForm(productId = it)) },
        )
    }
    composable<ProductForm> {
        ProductFormRoute(
            onClose = navController::popBackStack,
            onFinish = { navController.popBackStack() },
        )
    }
}
