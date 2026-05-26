package com.kiril.voiceconcierge.navigation

import androidx.annotation.StringRes
import com.kiril.voiceconcierge.R

sealed class AppDestination(val route: String, @StringRes val titleRes: Int) {
    data object Assistant : AppDestination("assistant", R.string.nav_assistant)
    data object History : AppDestination("history", R.string.nav_history)
    data object Settings : AppDestination("settings", R.string.nav_settings)
    data object Capabilities : AppDestination("capabilities", R.string.app_name)
    data object TelegramLinks : AppDestination("telegram_links", R.string.app_name)
    data object TelegramGroups : AppDestination("telegram_groups", R.string.app_name)
}
