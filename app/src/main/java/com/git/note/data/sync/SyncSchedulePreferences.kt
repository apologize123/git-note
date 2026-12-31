package com.git.note.data.sync

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 后台定时同步策略配置：
 * - [enabled] 是否启用 WorkManager 周期同步；
 * - [intervalMinutes] 同步间隔（WorkManager 周期任务最小 15 分钟）；
 * - [wifiOnly] 是否仅在 Wi-Fi（不计费网络）下执行同步。
 */
data class SyncScheduleSettings(
    val enabled: Boolean = true,
    val intervalMinutes: Long = DEFAULT_INTERVAL_MINUTES,
    val wifiOnly: Boolean = false
) {
    companion object {
        const val DEFAULT_INTERVAL_MINUTES = 15L
        const val MIN_INTERVAL_MINUTES = 15L
        val INTERVAL_OPTIONS_MINUTES = listOf(15L, 30L, 60L, 180L, 360L, 720L, 1440L)
    }
}

/** 后台定时同步偏好的持久化（SharedPreferences）。 */
class SyncSchedulePreferences(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(loadSettings())

    val settings: StateFlow<SyncScheduleSettings> = _settings.asStateFlow()

    fun setEnabled(enabled: Boolean) {
        save(_settings.value.copy(enabled = enabled))
    }

    fun setIntervalMinutes(minutes: Long) {
        val normalized = minutes
            .coerceAtLeast(SyncScheduleSettings.MIN_INTERVAL_MINUTES)
            .takeIf { it in SyncScheduleSettings.INTERVAL_OPTIONS_MINUTES }
            ?: SyncScheduleSettings.DEFAULT_INTERVAL_MINUTES
        save(_settings.value.copy(intervalMinutes = normalized))
    }

    fun setWifiOnly(wifiOnly: Boolean) {
        save(_settings.value.copy(wifiOnly = wifiOnly))
    }

    private fun save(updated: SyncScheduleSettings) {
        _settings.value = updated
        prefs.edit {
            putBoolean(KEY_ENABLED, updated.enabled)
            putLong(KEY_INTERVAL_MINUTES, updated.intervalMinutes)
            putBoolean(KEY_WIFI_ONLY, updated.wifiOnly)
        }
    }

    private fun loadSettings(): SyncScheduleSettings {
        val interval = prefs.getLong(KEY_INTERVAL_MINUTES, SyncScheduleSettings.DEFAULT_INTERVAL_MINUTES)
            .takeIf { it in SyncScheduleSettings.INTERVAL_OPTIONS_MINUTES }
            ?: SyncScheduleSettings.DEFAULT_INTERVAL_MINUTES
        return SyncScheduleSettings(
            enabled = prefs.getBoolean(KEY_ENABLED, true),
            intervalMinutes = interval,
            wifiOnly = prefs.getBoolean(KEY_WIFI_ONLY, false)
        )
    }

    private companion object {
        const val PREFS_NAME = "sync_schedule_preferences"
        const val KEY_ENABLED = "enabled"
        const val KEY_INTERVAL_MINUTES = "interval_minutes"
        const val KEY_WIFI_ONLY = "wifi_only"
    }
}
