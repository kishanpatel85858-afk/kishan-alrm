package com.example.ui.navigation

import kotlinx.serialization.Serializable

@Serializable
sealed interface AppRoute {
    @Serializable data object Splash : AppRoute
    @Serializable data object Onboarding : AppRoute
    @Serializable data object Home : AppRoute
    @Serializable data object AddAlarm : AppRoute
    @Serializable data class EditAlarm(val alarmId: Int) : AppRoute
    @Serializable data object MissionSelection : AppRoute
    @Serializable data object MissionConfig : AppRoute
    @Serializable data object BarcodeSetup : AppRoute
    @Serializable data object PhotoSetup : AppRoute
    @Serializable data object SleepDashboard : AppRoute
    @Serializable data object Premium : AppRoute
    @Serializable data object Settings : AppRoute
}
