package com.carcore.ui

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Top level destinations. */
enum class Screen(val title: String) {
    HOME("Home"),
    APPS("Apps"),
    REMOTE("Remote"),
    SETTINGS("Settings"),
    DIAGNOSTICS("Diagnostics"),
}

/**
 * Launcher navigation state. Kept outside Compose so remote commands such as
 * EXIT or OPTIONS can move the launcher, just like a physical button.
 */
object AppNavigation {
    private val _screen = MutableStateFlow(Screen.HOME)
    val screen: StateFlow<Screen> = _screen.asStateFlow()

    fun go(screen: Screen) {
        _screen.value = screen
    }

    /** @return false when already on Home, so the caller can forward BACK. */
    fun back(): Boolean {
        if (_screen.value == Screen.HOME) return false
        _screen.value = Screen.HOME
        return true
    }

    fun openHome() = go(Screen.HOME)
    fun openApps() = go(Screen.APPS)
    fun openSettings() = go(Screen.SETTINGS)
    fun openDiagnostics() = go(Screen.DIAGNOSTICS)
    fun openRemote() = go(Screen.REMOTE)
}
