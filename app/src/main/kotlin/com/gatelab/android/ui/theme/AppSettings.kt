package com.gatelab.android.ui.theme

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject

/**
 * Small app-wide preference store. Compose snapshot state means theme edits are applied
 * to the canvas and settings preview immediately, while SharedPreferences keeps them
 * across launches.
 */
object AppSettings {

    private const val PREFS_NAME = "gatelab_settings"
    private const val KEY_THEME = "theme_id"
    private const val KEY_CUSTOM_THEMES = "custom_themes"
    private const val KEY_SHOW_GRID = "show_grid"
    private const val KEY_SHOW_LABELS = "show_component_labels"
    private const val KEY_HIDE_DEFAULT_LABELS = "hide_default_component_labels"
    private const val KEY_KEEP_SCREEN_ON = "keep_screen_on"
    private const val KEY_HAPTICS = "haptics"
    private const val KEY_SNAP_GRID = "snap_to_grid"
    private const val KEY_SNAP_CONNECTIONS = "snap_to_connections"
    private const val KEY_HELPER_MESSAGES = "helper_messages"
    private const val KEY_LAUNCHER_ICON = "launcher_icon"
    private const val KEY_ONBOARDING_DONE = "onboarding_done"
    private const val KEY_TOUR_DONE = "tour_done"

    private var prefs: SharedPreferences? = null

    var themeId by mutableStateOf(ThemeCatalog.default.id)
        private set

    var customThemes by mutableStateOf<List<CircuitTheme>>(emptyList())
        private set

    var showGrid by mutableStateOf(true)
        private set

    var showComponentLabels by mutableStateOf(true)
        private set

    var hideDefaultComponentLabels by mutableStateOf(false)
        private set

    var keepScreenOn by mutableStateOf(false)
        private set

    var hapticsEnabled by mutableStateOf(true)
        private set

    var snapToGrid by mutableStateOf(true)
        private set

    var snapToConnections by mutableStateOf(true)
        private set

    var helperMessagesEnabled by mutableStateOf(false)
        private set

    var launcherIconId by mutableStateOf(LauncherIcon.default.id)
        private set

    var onboardingCompleted by mutableStateOf(false)
        private set

    var tourCompleted by mutableStateOf(false)
        private set

    val availableThemes: List<CircuitTheme>
        get() = ThemeCatalog.themes + customThemes

    val theme: CircuitTheme
        get() = themeById(themeId)

    val launcherIcon: LauncherIcon
        get() = LauncherIcon.fromId(launcherIconId)

    fun init(context: Context) {
        if (prefs != null) return
        val stored = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs = stored
        customThemes = loadCustomThemes(stored.getString(KEY_CUSTOM_THEMES, null))
        themeId = themeById(stored.getString(KEY_THEME, null)).id
        showGrid = stored.getBoolean(KEY_SHOW_GRID, true)
        showComponentLabels = stored.getBoolean(KEY_SHOW_LABELS, true)
        hideDefaultComponentLabels = stored.getBoolean(KEY_HIDE_DEFAULT_LABELS, false)
        keepScreenOn = stored.getBoolean(KEY_KEEP_SCREEN_ON, false)
        hapticsEnabled = stored.getBoolean(KEY_HAPTICS, true)
        snapToGrid = stored.getBoolean(KEY_SNAP_GRID, true)
        snapToConnections = stored.getBoolean(KEY_SNAP_CONNECTIONS, true)
        helperMessagesEnabled = stored.getBoolean(KEY_HELPER_MESSAGES, false)
        launcherIconId = LauncherIcon.fromId(stored.getString(KEY_LAUNCHER_ICON, null)).id
        onboardingCompleted = stored.getBoolean(KEY_ONBOARDING_DONE, false)
        tourCompleted = stored.getBoolean(KEY_TOUR_DONE, false)
    }

    fun setTheme(id: String) {
        val theme = themeById(id)
        themeId = theme.id
        prefs?.edit()?.putString(KEY_THEME, theme.id)?.apply()
    }

    fun saveCustomTheme(spec: CustomThemeSpec) {
        val theme = spec.toTheme()
        customThemes = customThemes.filterNot { it.id == theme.id } + theme
        persistCustomThemes()
        setTheme(theme.id)
    }

    fun deleteCustomTheme(id: String) {
        customThemes = customThemes.filterNot { it.id == id }
        persistCustomThemes()
        if (themeId == id) {
            setTheme(ThemeCatalog.default.id)
        }
    }

    fun updateShowGrid(enabled: Boolean) {
        showGrid = enabled
        prefs?.edit()?.putBoolean(KEY_SHOW_GRID, enabled)?.apply()
    }

    fun updateShowComponentLabels(enabled: Boolean) {
        showComponentLabels = enabled
        prefs?.edit()?.putBoolean(KEY_SHOW_LABELS, enabled)?.apply()
    }

    fun updateHideDefaultComponentLabels(enabled: Boolean) {
        hideDefaultComponentLabels = enabled
        prefs?.edit()?.putBoolean(KEY_HIDE_DEFAULT_LABELS, enabled)?.apply()
    }

    fun updateKeepScreenOn(enabled: Boolean) {
        keepScreenOn = enabled
        prefs?.edit()?.putBoolean(KEY_KEEP_SCREEN_ON, enabled)?.apply()
    }

    fun updateHapticsEnabled(enabled: Boolean) {
        hapticsEnabled = enabled
        prefs?.edit()?.putBoolean(KEY_HAPTICS, enabled)?.apply()
    }

    fun updateSnapToGrid(enabled: Boolean) {
        snapToGrid = enabled
        prefs?.edit()?.putBoolean(KEY_SNAP_GRID, enabled)?.apply()
    }

    fun updateSnapToConnections(enabled: Boolean) {
        snapToConnections = enabled
        prefs?.edit()?.putBoolean(KEY_SNAP_CONNECTIONS, enabled)?.apply()
    }

    fun updateHelperMessagesEnabled(enabled: Boolean) {
        helperMessagesEnabled = enabled
        prefs?.edit()?.putBoolean(KEY_HELPER_MESSAGES, enabled)?.apply()
    }

    fun updateLauncherIcon(id: String) {
        val icon = LauncherIcon.fromId(id)
        launcherIconId = icon.id
        prefs?.edit()?.putString(KEY_LAUNCHER_ICON, icon.id)?.apply()
    }

    fun completeOnboarding() {
        onboardingCompleted = true
        prefs?.edit()?.putBoolean(KEY_ONBOARDING_DONE, true)?.apply()
    }

    fun completeTour() {
        tourCompleted = true
        prefs?.edit()?.putBoolean(KEY_TOUR_DONE, true)?.apply()
    }

    fun resetOnboarding() {
        onboardingCompleted = false
        tourCompleted = false
        prefs?.edit()
            ?.putBoolean(KEY_ONBOARDING_DONE, false)
            ?.putBoolean(KEY_TOUR_DONE, false)
            ?.apply()
    }

    fun resetAll() {
        themeId = ThemeCatalog.default.id
        showGrid = true
        showComponentLabels = true
        hideDefaultComponentLabels = false
        keepScreenOn = false
        hapticsEnabled = true
        snapToGrid = true
        snapToConnections = true
        helperMessagesEnabled = false
        launcherIconId = LauncherIcon.default.id
        val keepOnboarding = onboardingCompleted
        val keepTour = tourCompleted
        prefs?.edit()?.clear()?.apply()
        persistCustomThemes()
        prefs?.edit()
            ?.putBoolean(KEY_ONBOARDING_DONE, keepOnboarding)
            ?.putBoolean(KEY_TOUR_DONE, keepTour)
            ?.apply()
    }

    private fun themeById(id: String?): CircuitTheme =
        availableThemes.firstOrNull { it.id == id } ?: ThemeCatalog.default

    private fun persistCustomThemes() {
        val payload = JSONArray()
        customThemes.forEach { theme ->
            val spec = theme.toCustomSpec() ?: return@forEach
            payload.put(JSONObject().apply {
                put("id", spec.id)
                put("name", spec.name)
                put("isDark", spec.isDark)
                put("canvas", spec.canvas)
                put("fill", spec.fill)
                put("accent", spec.accent)
                put("signalOn", spec.signalOn)
            })
        }
        prefs?.edit()?.putString(KEY_CUSTOM_THEMES, payload.toString())?.apply()
    }

    private fun loadCustomThemes(raw: String?): List<CircuitTheme> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val payload = JSONArray(raw)
            buildList {
                for (index in 0 until payload.length()) {
                    val obj = payload.optJSONObject(index) ?: continue
                    val id = obj.optString("id")
                    if (id.isBlank()) continue
                    add(
                        CustomThemeSpec(
                            id = id,
                            name = obj.optString("name", "Custom theme"),
                            isDark = obj.optBoolean("isDark", true),
                            canvas = obj.optLong("canvas", 0xFF0B1017L),
                            fill = obj.optLong("fill", 0xFF17212DL),
                            accent = obj.optLong("accent", 0xFF38BDF8L),
                            signalOn = obj.optLong("signalOn", 0xFF22C55EL)
                        ).toTheme()
                    )
                }
            }
        }.getOrDefault(emptyList())
    }
}
