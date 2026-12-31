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
            versionName = packageInfo?.versionName?.takeIf { it.isNotBlank() } ?: "1.0",
            versionCode = packageInfo?.longVersionCode ?: 1L,
            packageName = packageName,
            minSdk = appInfo.minSdkVersion,
            targetSdk = appInfo.targetSdkVersion,
            platform = "Android ${Build.VERSION.RELEASE}（API ${Build.VERSION.SDK_INT}）",
            description = "本地优先的 Markdown 笔记应用：笔记与图片只保存在应用私有目录，支持文件夹分类、" +
                "三种编辑模式与可自定义的工具栏、字号。",
            features = listOf(
                "文件夹分类：抽屉中显示全部笔记与文件夹，支持新建、重命名、删除",
                "Markdown 编辑器：编辑 / 所见所得（左右分栏）/ 预览三种模式，所选模式自动保存",
                "快捷工具栏：常见 Markdown 操作、本机图片与网络图片插入，可拖动排序、开关显示",
                "字号设置：编辑区、预览正文与一至六级标题字号独立调节，支持一键恢复默认",
                "自动保存：输入停顿后自动保存，笔记文件名随标题实时更新"
            ),
            techStack = listOf(
                "Kotlin 2.5.0",
                "Jetpack Compose（BOM 2026.09.00，Material 3）",
                "Navigation 3 1.2.0（类型安全路由与自定义转场）",
                "Koin 4.2.2（依赖注入、导航与 ViewModel）",
                "kotlinx.serialization 1.11.0",
                "multiplatform-markdown-renderer 0.46.0（含 M3、Coil 3 扩展）",
                "Coil 3.7.0（本地与网络图片加载）",
                "reorderable 3.1.0（工具栏拖动排序）"
            ),
            storageDescription = "笔记保存在应用私有目录 filesDir/notes 下（.md 文件），图片保存在 filesDir/notes/media 下"
        )
    }
}
