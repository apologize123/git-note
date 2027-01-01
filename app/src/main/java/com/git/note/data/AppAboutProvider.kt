package com.git.note.data

import android.content.Context
import android.os.Build

/**
 * 设置页「关于」弹窗展示的应用信息。
 * 名称、版本号、包名、SDK 版本等在运行时从 PackageManager 读取，其余内容来自当前项目配置与已实现功能。
 */
data class AppAboutInfo(
    val appName: String,
    val versionName: String,
    val versionCode: Long,
    val packageName: String,
    val minSdk: Int,
    val targetSdk: Int,
    val platform: String,
    val description: String,
    val features: List<String>,
    val techStack: List<String>,
    val storageDescription: String
) {
    /** 例如「1.0（1）」 */
    val versionText: String
        get() = "$versionName（$versionCode）"
}

/** 读取当前安装包的应用信息，生成「关于」弹窗所需数据。 */
class AppAboutProvider(
    private val context: Context
) {

    fun load(): AppAboutInfo {
        val packageName = context.packageName
        val packageInfo = runCatching {
            context.packageManager.getPackageInfo(packageName, 0)
        }.getOrNull()
        val appName = runCatching {
            context.applicationInfo.loadLabel(context.packageManager).toString()
        }.getOrNull().orEmpty().ifBlank { "git-note" }
        val appInfo = context.applicationInfo

        return AppAboutInfo(
            appName = appName,
            versionName = packageInfo?.versionName?.takeIf { it.isNotBlank() } ?: "0.0.1",
            versionCode = packageInfo?.longVersionCode ?: 1L,
            packageName = packageName,
            minSdk = appInfo.minSdkVersion,
            targetSdk = appInfo.targetSdkVersion,
            platform = "Android ${Build.VERSION.RELEASE}（API ${Build.VERSION.SDK_INT}）",
            description = "本地优先的 Markdown 笔记应用：笔记与图片只保存在应用私有目录，支持文件夹管理、" +
                "Markdown 编辑与预览、全文搜索索引、Git 同步与后台定时同步。",
            features = listOf(
                "笔记与文件夹管理：全部笔记 / 文件夹分类、置顶、重命名、移动、删除",
                "Markdown 编辑器：编辑 / 所见所得 / 预览三种模式，可自定义工具栏与各级字号",
                "快捷工具栏：常见 Markdown 操作、本机图片导入、网络图片插入，可拖动排序、开关显示",
                "预览增强：GFM 表格、任务列表可点击切换、搜索关键字高亮并定位到第一处",
                "自动保存：输入停顿后自动保存，延迟可调，笔记文件名随标题同步更新",
                "全文搜索与索引：Room 3 索引、标题/正文命中摘要、自动重建策略与手动重建",
                "Git 同步：JGit 8、HTTP/HTTPS 与自签证书、冲突解决、历史无关处理与后台定时同步"
            ),
            techStack = listOf(
                "Kotlin 2.5.0",
                "Jetpack Compose（BOM 2026.09.00，Material 3）",
                "Navigation 3 1.2.0（类型安全路由）",
                "Koin 4.2.2（依赖注入）",
                "Room 3 3.0.3（全文搜索索引）",
                "JGit 8.0.0 + WorkManager 2.10.0（Git 同步与后台任务）",
                "kotlinx.serialization 1.11.0 / Coroutines 1.10.2",
                "multiplatform-markdown-renderer 0.46.0（含 M3、Coil 3 扩展）",
                "Coil 3.7.0（本地与网络图片加载）",
                "reorderable 3.1.0（工具栏拖动排序）"
            ),
            storageDescription = "笔记与图片保存在应用私有目录 filesDir/notes 下（图片默认位于 media，可在设置中修改目录名）；" +
                "搜索索引保存在 Room 数据库 note_index.db，Git 同步配置与加密凭据保存在应用私有偏好中。"
        )
    }
}
