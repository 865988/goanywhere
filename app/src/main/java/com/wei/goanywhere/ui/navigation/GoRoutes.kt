package com.wei.goanywhere.ui.navigation

import kotlinx.serialization.Serializable

@Serializable
data object WelcomeRoute

@Serializable
data object MapRoute

@Serializable
data object HistoryRoute

@Serializable
data object SettingsRoute

object NavResultKeys {
    const val SELECTED_NAME = "selected_history_name"
    const val SELECTED_BD09_LNG = "selected_history_bd09_lng"
    const val SELECTED_BD09_LAT = "selected_history_bd09_lat"
    const val SELECTED_OFFSET_MSG = "selected_history_offset_msg"
}
