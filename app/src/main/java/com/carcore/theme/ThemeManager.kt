package com.carcore.theme

import com.carcore.storage.Prefs
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Owns the active theme and notifies the UI when it changes. */
class ThemeManager(private val prefs: Prefs) {

    private val _theme = MutableStateFlow(ThemeCatalog.byId(prefs.themeId, prefs.customAccent))
    val theme: StateFlow<ThemeSpec> = _theme.asStateFlow()

    fun current(): ThemeSpec = _theme.value

    fun select(themeId: String) {
        prefs.themeId = themeId
        _theme.value = ThemeCatalog.byId(themeId, prefs.customAccent)
    }

    fun setCustomAccent(color: Int) {
        prefs.customAccent = color
        if (prefs.themeId == ThemeCatalog.CUSTOM_ID) {
            _theme.value = ThemeCatalog.custom(color)
        }
    }

    fun setReduceAnimations(enabled: Boolean) {
        prefs.reduceAnimations = enabled
        val base = _theme.value
        _theme.value = base.copy(animationScale = if (enabled) 0.5f else 1f)
    }
}
