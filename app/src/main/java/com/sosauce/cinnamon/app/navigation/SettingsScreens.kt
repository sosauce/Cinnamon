package com.sosauce.cinnamon.app.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

@Serializable
sealed class SettingsScreens : NavKey {

    @Serializable
    data object Settings : SettingsScreens()

    @Serializable
    data object LookAndFeel : SettingsScreens()

    @Serializable
    data object Messages : SettingsScreens()

    @Serializable
    data object Contacts : SettingsScreens()

    @Serializable
    data object Blocked : SettingsScreens()

    @Serializable
    data object Phone : SettingsScreens()

    @Serializable
    data object Behavior : SettingsScreens()

    @Serializable
    data object Navigation : SettingsScreens()

    @Serializable
    data object Backup : SettingsScreens()

    @Serializable
    data object Permissions : SettingsScreens()

    @Serializable
    data object Privacy : SettingsScreens()

}