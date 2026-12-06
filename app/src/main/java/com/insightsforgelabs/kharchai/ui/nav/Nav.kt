package com.insightsforgelabs.kharchai.ui.nav

sealed class Screen(val route: String) {
    data object Onboarding : Screen("onboarding")
    data object Activation : Screen("activation")
    data object Home : Screen("home")
    data object AddExpense : Screen("add_expense")
    data object Drafts : Screen("drafts")
    data object Insights : Screen("insights")
    data object Ai : Screen("ai")
    data object Settings : Screen("settings")
    data object History : Screen("history")
    data object Accounts : Screen("accounts")
    data object Planned : Screen("planned")
}
