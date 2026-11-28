package com.rudnam.app.navigation

/**
 * Top-level destinations in Rudnam's modular navigation shell.
 * Add new feature routes here as Rudnam grows.
 */
sealed class RudnamDestination(val route: String) {
    data object Home : RudnamDestination("home")
    data object WakePing : RudnamDestination("feature/wakeping")
}
