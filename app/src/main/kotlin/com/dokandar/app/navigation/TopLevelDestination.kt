package com.dokandar.app.navigation

import androidx.annotation.StringRes
import androidx.compose.ui.graphics.vector.ImageVector
import com.dokandar.app.R
import com.dokandar.core.designsystem.icon.DkIcons
import com.dokandar.feature.cashbox.navigation.CashboxHome
import com.dokandar.feature.khata.navigation.KhataHome
import com.dokandar.feature.settings.navigation.MenuHome
import com.dokandar.feature.stock.navigation.StockHome
import kotlin.reflect.KClass

/** The four bottom-bar tabs, in order. The bar shows only on these roots. */
enum class TopLevelDestination(
    val route: Any,
    val routeClass: KClass<*>,
    @StringRes val label: Int,
    val icon: ImageVector,
) {
    KHATA(KhataHome, KhataHome::class, R.string.tab_khata, DkIcons.Khata),
    CASHBOX(CashboxHome, CashboxHome::class, R.string.tab_cashbox, DkIcons.Cashbox),
    STOCK(StockHome, StockHome::class, R.string.tab_stock, DkIcons.Stock),
    MENU(MenuHome, MenuHome::class, R.string.tab_menu, DkIcons.Menu),
}
