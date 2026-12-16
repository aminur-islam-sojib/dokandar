package com.dokandar.app.navigation

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.dokandar.app.R
import com.dokandar.feature.cashbox.navigation.CashboxHome
import com.dokandar.feature.khata.navigation.KhataHome
import com.dokandar.feature.settings.navigation.MenuHome
import com.dokandar.feature.stock.navigation.StockHome
import kotlin.reflect.KClass
import com.dokandar.core.designsystem.R as DsR

/** The four bottom-bar tabs, in order. The bar shows only on these roots. */
enum class TopLevelDestination(
    val route: Any,
    val routeClass: KClass<*>,
    @StringRes val label: Int,
    @DrawableRes val icon: Int,
) {
    KHATA(KhataHome, KhataHome::class, R.string.tab_khata, DsR.drawable.ic_tab_khata),
    CASHBOX(CashboxHome, CashboxHome::class, R.string.tab_cashbox, DsR.drawable.ic_tab_cashbox),
    STOCK(StockHome, StockHome::class, R.string.tab_stock, DsR.drawable.ic_tab_stock),
    MENU(MenuHome, MenuHome::class, R.string.tab_menu, DsR.drawable.ic_tab_menu),
}
