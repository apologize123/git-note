package com.git.note.data

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** 全文索引自动重建时机。 */
enum class AutoRebuildTiming(val label: String, val description: String) {
    /** 仅当检测到索引与磁盘不一致/缺失等异常时重建（默认推荐） */
    ON_DEMAND("按需（检测到异常时）", "仅在索引缺失或与磁盘文件不一致时自动重建"),

    /** 每次应用启动时全量重建 */
    APP_START("启动应用时", "每次打开应用都重新扫描全部笔记并重建索引"),

    /** 每次进入搜索页时全量重建 */
    SEARCH_OPEN("进入搜索页时", "每次打开搜索页前重新扫描全部笔记并重建索引")
}

/** 全文索引维护配置。 */
data class SearchIndexSettings(
    val autoRebuildEnabled: Boolean = true,
    val autoRebuildTiming: AutoRebuildTiming = AutoRebuildTiming.ON_DEMAND
)

/** 全文索引配置与上次重建时间的持久化。 */
class SearchIndexPreferences(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(loadSettings())

    val settings: StateFlow<SearchIndexSettings> = _settings.asStateFlow()

    fun setAutoRebuildEnabled(enabled: Boolean) {
        val updated = _settings.value.copy(autoRebuildEnabled = enabled)
        _settings.value = updated
        prefs.edit { putBoolean(KEY_AUTO_REBUILD_ENABLED, enabled) }
    }

    fun setAutoRebuildTiming(timing: AutoRebuildTiming) {
        val updated = _settings.value.copy(autoRebuildTiming = timing)
        _settings.value = updated
        prefs.edit { putString(KEY_AUTO_REBUILD_TIMING, timing.name) }
    }

    fun lastRebuiltAt(): Long? =
        prefs.getLong(KEY_LAST_REBUILT_AT, 0L).takeIf { it > 0L }

    fun setLastRebuiltAt(timestamp: Long) {
        prefs.edit { putLong(KEY_LAST_REBUILT_AT, timestamp) }
    }

    private fun loadSettings(): SearchIndexSettings {
        val timing = prefs.getString(KEY_AUTO_REBUILD_TIMING, null)
            ?.let { name -> AutoRebuildTiming.entries.firstOrNull { it.name == name } }
            ?: AutoRebuildTiming.ON_DEMAND
        return SearchIndexSettings(
            autoRebuildEnabled = prefs.getBoolean(KEY_AUTO_REBUILD_ENABLED, true),
            autoRebuildTiming = timing
        )
    }

    private companion object {
        const val PREFS_NAME = "search_index_preferences"
        const val KEY_AUTO_REBUILD_ENABLED = "auto_rebuild_enabled"
        const val KEY_AUTO_REBUILD_TIMING = "auto_rebuild_timing"
        const val KEY_LAST_REBUILT_AT = "last_rebuilt_at"
    }
}
