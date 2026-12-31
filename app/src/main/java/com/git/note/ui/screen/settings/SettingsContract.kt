package com.git.note.ui.screen.settings

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable


/**
 * Object used for a type safe destination to a Settings route
 */
@Serializable
data object SettingsDestination : NavKey

/**
 * UI State that represents SettingsScreen
 **/
data class SettingsState(
    val title: String = "设置"
)

/**
 * Settings Actions emitted from the UI Layer
 * passed to the coordinator to handle
 **/
data class SettingsActions(
    val onBack: () -> Unit = {}
)


