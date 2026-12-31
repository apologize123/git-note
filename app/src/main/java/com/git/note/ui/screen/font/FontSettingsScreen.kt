package com.git.note.ui.screen.font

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
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.git.note.data.EditorFontSizes
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FontSettingsScreen(
    state: FontSettingsState,
    actions: FontSettingsActions
) {
    val fonts = state.fontSizes
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(text = state.title) },
                navigationIcon = {
                    IconButton(onClick = actions.onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "返回"
                        )
                    }
                },
                actions = {
                    // 一键恢复默认字体大小（已是默认时禁用）
                    TextButton(
                        onClick = actions.onResetFontSizes,
                        enabled = fonts != EditorFontSizes()
                    ) {
                        Text(text = "恢复默认")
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
            FontSampleCard(fonts = fonts)

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "编辑器",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    FontSizeSlider(
                        label = "编辑区字体大小",
                        valueSp = fonts.editorSp,
                        minSp = EditorFontSizes.MIN_EDITOR_SP,
                        maxSp = EditorFontSizes.MAX_EDITOR_SP,
                        onValueChange = actions.onEditorFontSizeChange
                    )
                }
            }

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "预览",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    FontSizeSlider(
                        label = "正文字体大小",
                        valueSp = fonts.previewBodySp,
                        minSp = EditorFontSizes.MIN_PREVIEW_BODY_SP,
                        maxSp = EditorFontSizes.MAX_PREVIEW_BODY_SP,
                        onValueChange = actions.onPreviewBodyFontSizeChange
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                    Text(
                        text = "标题字号",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    for (level in 1..6) {
                        FontSizeSlider(
                            label = "标题 H$level",
                            valueSp = fonts.headingSp(level),
                            minSp = EditorFontSizes.MIN_PREVIEW_HEADING_SP,
                            maxSp = EditorFontSizes.MAX_PREVIEW_HEADING_SP,
                            onValueChange = { sp -> actions.onPreviewHeadingFontSizeChange(level, sp) }
                        )
                    }
                }
            }
        }
    }
}

/** 按当前配置实时展示标题与正文样例 */
@Composable
private fun FontSampleCard(fonts: EditorFontSizes) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "效果预览",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "标题示例",
                fontWeight = FontWeight.Bold,
                fontSize = fonts.previewH1Sp.sp,
                lineHeight = (fonts.previewH1Sp * 1.25f).sp,
                maxLines = 1
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "这是预览正文效果，调整字号后保存即可在预览中生效。",
                fontSize = fonts.previewBodySp.sp,
                lineHeight = fonts.previewBodyLineHeightSp.sp
            )
        }
    }
}

@Composable
private fun FontSizeSlider(
    label: String,
    valueSp: Float,
    minSp: Float,
    maxSp: Float,
    onValueChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = "${valueSp.roundToInt()} sp",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Slider(
            value = valueSp.coerceIn(minSp, maxSp),
            onValueChange = { onValueChange(it.roundToInt().toFloat()) },
            valueRange = minSp..maxSp,
            steps = ((maxSp - minSp).roundToInt() - 1).coerceAtLeast(0)
        )
    }
}

@Composable
@Preview(name = "FontSettings")
private fun FontSettingsScreenPreview() {
    FontSettingsScreen(
        state = FontSettingsState(),
        actions = FontSettingsActions()
    )
}
