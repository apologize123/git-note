package com.git.note.ui.screen.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.git.note.data.AppAboutInfo
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    state: SettingsState,
    actions: SettingsActions
) {
    if (state.isAboutDialogVisible) {
        state.aboutInfo?.let { aboutInfo ->
            AboutDialog(info = aboutInfo, onDismiss = actions.onDismissAbout)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(text = state.title)
                },
                navigationIcon = {
                    IconButton(onClick = actions.onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "返回"
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            SettingsEntryCard(
                title = "工具栏",
                subtitle = "已显示 ${state.visibleToolbarCount} / ${state.totalToolbarCount} 项，点击进入可拖动排序、开关按钮",
                onClick = actions.onOpenToolbarSettings
            )
            SettingsEntryCard(
                title = "字体大小",
                subtitle = "编辑区 ${state.fontSizes.editorSp.roundToInt()} sp · 预览正文 ${state.fontSizes.previewBodySp.roundToInt()} sp · 标题 H1 ${state.fontSizes.previewH1Sp.roundToInt()} sp，点击进入调整",
                onClick = actions.onOpenFontSettings
            )
            SettingsEntryCard(
                title = "关于",
                subtitle = state.aboutInfo?.let { "版本 ${it.versionText} · 查看应用信息、功能与技术栈" }
                    ?: "查看应用信息、功能与技术栈",
                onClick = actions.onShowAbout
            )
        }
    }
}

@Composable
private fun SettingsEntryCard(
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = "进入$title"
            )
        }
    }
}

/** 「关于」弹窗：内容由 [AppAboutInfo] 根据当前项目与安装包信息生成。 */
@Composable
private fun AboutDialog(
    info: AppAboutInfo,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Default.Info,
                contentDescription = null
            )
        },
        title = {
            Text(text = "关于 ${info.appName}")
        },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    text = info.description,
                    style = MaterialTheme.typography.bodyMedium
                )

                AboutSectionTitle("版本信息")
                AboutInfoLine("版本", info.versionText)
                AboutInfoLine("包名", info.packageName)
                AboutInfoLine("SDK", "minSdk ${info.minSdk} · targetSdk ${info.targetSdk}")
                AboutInfoLine("运行环境", info.platform)

                AboutSectionTitle("主要功能")
                info.features.forEach { AboutBullet(it) }

                AboutSectionTitle("技术栈")
                info.techStack.forEach { AboutBullet(it) }

                AboutSectionTitle("存储位置")
                Text(
                    text = info.storageDescription,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(text = "知道了")
            }
        }
    )
}

@Composable
private fun AboutSectionTitle(text: String) {
    HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary
    )
}

@Composable
private fun AboutInfoLine(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier
                .weight(1f)
                .padding(start = 12.dp)
        )
    }
}

@Composable
private fun AboutBullet(text: String) {
    Text(
        text = "• $text",
        style = MaterialTheme.typography.bodySmall,
        modifier = Modifier.padding(vertical = 2.dp)
    )
}

@Composable
@Preview(name = "Settings")
private fun SettingsScreenPreview() {
    SettingsScreen(
        state = SettingsState(visibleToolbarCount = 12, totalToolbarCount = 16),
        actions = SettingsActions()
    )
}
