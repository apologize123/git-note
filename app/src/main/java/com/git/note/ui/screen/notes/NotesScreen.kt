package com.git.note.ui.screen.notes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.SyncDisabled
import androidx.compose.material.icons.filled.SyncProblem
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.git.note.data.Note
import com.git.note.data.NoteFolder
import com.git.note.data.git.GitSyncPhase
import com.git.note.data.git.GitSyncStatus
import androidx.compose.material3.LinearProgressIndicator
import com.git.note.ui.screen.notes.components.FolderDialogHost
import com.git.note.ui.screen.notes.components.NotesDrawer
import com.git.note.ui.theme.GitnoteTheme
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotesScreen(
    state: NotesState,
    actions: NotesActions
) {
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    // 一次性提示消息
    LaunchedEffect(state.message) {
        val message = state.message ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        actions.onMessageShown()
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            NotesDrawer(
                folders = state.folders,
                selectedFolder = state.selectedFolder,
                onSelectFolder = { folder ->
                    actions.onSelectFolder(folder)
                    scope.launch { drawerState.close() }
                },
                onCreateFolder = {
                    actions.onRequestCreateFolder()
                    scope.launch { drawerState.close() }
                },
                onRenameFolder = actions.onRequestRenameFolder,
                onDeleteFolder = actions.onRequestDeleteFolder
            )
        }
    ) {
        Scaffold(
            topBar = {
                Column {
                    TopAppBar(
                        title = {
                            Text(
                                text = state.title,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                    navigationIcon = {
                        IconButton(onClick = { scope.launch { drawerState.open() } }) {
                            Icon(
                                imageVector = Icons.Default.Menu,
                                contentDescription = "打开文件夹列表"
                            )
                        }
                    },
                        actions = {
                            IconButton(onClick = actions.onOpenSearch) {
                                Icon(
                                    imageVector = Icons.Default.Search,
                                    contentDescription = "搜索笔记"
                                )
                            }
                            SyncStatusIconButton(
                                status = state.gitStatus,
                                onClick = actions.onSyncClick
                            )
                            IconButton(onClick = actions.onOpenSettings) {
                                Icon(
                                    imageVector = Icons.Default.Settings,
                                    contentDescription = "设置"
                                )
                            }
                        }
                    )
                    if (state.gitStatus.configured && state.gitStatus.phase == GitSyncPhase.SYNCING) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                }
            },
            floatingActionButton = {
                FloatingActionButton(onClick = actions.onAddNote) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "添加笔记"
                    )
                }
            },
            snackbarHost = { SnackbarHost(snackbarHostState) }
        ) { innerPadding ->
            NotesListContent(
                notes = state.notes,
                isLoading = state.isLoading,
                selectedFolder = state.selectedFolder,
                contentPadding = innerPadding,
                onOpenNote = actions.onOpenNote
            )
        }
    }

    state.folderDialog?.let { dialog ->
        FolderDialogHost(dialog = dialog, actions = actions)
    }
}

@Composable
private fun NotesListContent(
    notes: List<Note>,
    isLoading: Boolean,
    selectedFolder: String?,
    contentPadding: PaddingValues,
    onOpenNote: (String) -> Unit
) {
    when {
        isLoading && notes.isEmpty() -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(contentPadding),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        }

        notes.isEmpty() -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(contentPadding)
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Outlined.Description,
                        contentDescription = null,
                        modifier = Modifier.size(56.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = if (selectedFolder == null) "还没有笔记" else "「$selectedFolder」里还没有笔记",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "点击右下角 + 新建一篇 Markdown 笔记",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        else -> {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(contentPadding),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(notes, key = { it.relativePath }) { note ->
                    NoteListItem(
                        note = note,
                        showFolder = selectedFolder == null,
                        onClick = { onOpenNote(note.relativePath) }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NoteListItem(
    note: Note,
    showFolder: Boolean,
    onClick: () -> Unit
) {
    Card(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Text(
                text = note.title,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (showFolder) {
                    Icon(
                        imageVector = Icons.Default.Folder,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = note.folder ?: "未分类",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = " · ",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = formatTime(note.lastModified),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun formatTime(timeMillis: Long): String {
    val formatter = remember { SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()) }
    return remember(timeMillis) { formatter.format(Date(timeMillis)) }
}

/**
 * 顶栏同步按钮：根据 Git 同步状态展示不同图标、颜色与角标。
 * - 未配置：SyncDisabled 灰色
 * - 未同步（已配置但从未同步）：Sync 灰色
 * - 同步中：进度圈
 * - 已同步：CloudDone 主色
 * - 有冲突：SyncProblem 错误色 + 冲突数量角标
 * - 历史无关等待选择：SyncProblem 错误色 + 小圆点
 * - 同步失败：SyncProblem 错误色 + 小圆点
 */
@Composable
private fun SyncStatusIconButton(
    status: GitSyncStatus,
    onClick: () -> Unit
) {
    val unsynced = status.phase == GitSyncPhase.IDLE &&
        (status.dirty || status.ahead > 0 || status.lastSyncAt == null)
    val contentDescription = when {
        !status.configured -> "Git 同步未配置"
        status.phase == GitSyncPhase.SYNCING -> "正在同步"
        status.phase == GitSyncPhase.CONFLICT -> "有 ${status.conflictCount} 个冲突待解决"
        status.phase == GitSyncPhase.UNRELATED_HISTORIES -> "本地与远端历史无关，等待选择"
        status.phase == GitSyncPhase.ERROR -> "同步失败${status.error?.let { "：$it" }.orEmpty()}"
        unsynced && status.dirty -> "有未同步的修改"
        unsynced && status.ahead > 0 -> "有 ${status.ahead} 个本地提交待推送"
        unsynced -> "未同步"
        else -> "已同步"
    }

    IconButton(onClick = onClick) {
        if (status.configured && status.phase == GitSyncPhase.SYNCING) {
            CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                strokeWidth = 2.dp
            )
            return@IconButton
        }

        val showBadge = status.configured && (
            (status.phase == GitSyncPhase.CONFLICT && status.conflictCount > 0) ||
                status.phase == GitSyncPhase.UNRELATED_HISTORIES ||
                status.phase == GitSyncPhase.ERROR ||
                (unsynced && (status.dirty || status.ahead > 0))
            )
        BadgedBox(
            badge = {
                if (showBadge) {
                    if (status.phase == GitSyncPhase.CONFLICT && status.conflictCount > 0) {
                        Badge { Text(status.conflictCount.toString()) }
                    } else {
                        Badge()
                    }
                }
            }
        ) {
            val icon = when {
                !status.configured -> Icons.Default.SyncDisabled
                status.phase == GitSyncPhase.CONFLICT ||
                    status.phase == GitSyncPhase.UNRELATED_HISTORIES ||
                    status.phase == GitSyncPhase.ERROR -> Icons.Default.SyncProblem
                status.phase == GitSyncPhase.IDLE && !unsynced -> Icons.Default.CloudDone
                else -> Icons.Default.Sync
            }
            val tint = when {
                !status.configured -> MaterialTheme.colorScheme.onSurfaceVariant
                status.phase == GitSyncPhase.ERROR ||
                    status.phase == GitSyncPhase.UNRELATED_HISTORIES ||
                    status.phase == GitSyncPhase.CONFLICT -> MaterialTheme.colorScheme.error
                status.phase == GitSyncPhase.IDLE && !unsynced -> MaterialTheme.colorScheme.primary
                unsynced -> MaterialTheme.colorScheme.tertiary
                else -> MaterialTheme.colorScheme.onSurfaceVariant
            }
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint
            )
        }
    }
}

@Composable
@Preview(name = "Notes", showBackground = true)
private fun NotesScreenPreview() {
    val now = System.currentTimeMillis()
    GitnoteTheme(dynamicColor = false) {
        NotesScreen(
            state = NotesState(
                title = "全部笔记",
                folders = listOf(NoteFolder("工作"), NoteFolder("生活")),
                notes = listOf(
                    Note(title = "未命名笔记", folder = null, lastModified = now, relativePath = "未命名笔记.md"),
                    Note(title = "周报", folder = "工作", lastModified = now - 3_600_000, relativePath = "工作/周报.md"),
                    Note(title = "购物清单", folder = "生活", lastModified = now - 7_200_000, relativePath = "生活/购物清单.md")
                )
            ),
            actions = NotesActions()
        )
    }
}
