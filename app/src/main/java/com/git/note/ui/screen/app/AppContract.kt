package com.git.note.ui.screen.app

/**
 * UI State that represents AppScreen
 **/
data class AppState(
    val title: String = "GitNote"
)

/**
 * App Actions emitted from the UI Layer
 * passed to the coordinator to handle
 **/
class AppActions
