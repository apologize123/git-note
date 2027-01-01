package com.git.note.ui.screen.notes

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.SyncDisabled
import androidx.compose.material.icons.filled.SyncProblem
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.git.note.data.Note
import com.git.note.data.NoteFolder
import com.git.note.data.git.GitSyncPhase
import com.git.note.data.git.GitSyncStatus
import androidx.compose.foundation.ExperimentalFoundationApi
import com.git.note.ui.screen.notes.components.FolderDialogHost
import com.git.note.ui.screen.notes.components.NoteActionSheet
import com.git.note.ui.screen.notes.components.NoteDialogHost
import com.git.note.ui.screen.notes.components.NotesDrawer
import com.git.note.ui.theme.GitnoteTheme
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotesScreen(
    state: NotesState,
    actions: NotesActions
) {
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var actionNote by remember { mutableStateOf<Note?>(null) }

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
                allNotesCount = state.allNotesCount,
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
                            Column {
                                Text(
                                    text = state.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = when {
                                        state.isLoading && state.notes.isEmpty() -> "加载中…"
                                        else -> "共 ${state.notes.size} 篇笔记"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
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
                    AnimatedVisibility(
                        visible = state.gitStatus.configured &&
                            state.gitStatus.phase == GitSyncPhase.SYNCING
                    ) {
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
                onOpenNote = actions.onOpenNote,
                onAddNote = actions.onAddNote,
                scrollToTopToken = state.scrollToTopToken,
                onLongClickNote = { actionNote = it }
            )
        }
    }

    actionNote?.let { note ->
        NoteActionSheet(
            note = note,
            onDismiss = { actionNote = null },
            onTogglePin = {
                actionNote = null
                actions.onTogglePinNote(note.relativePath)
            },
            onRename = {
                actionNote = null
                actions.onRequestRenameNote(note.relativePath, note.title)
            },
            onMove = {
                actionNote = null
                actions.onRequestMoveNote(note.relativePath, note.title, note.folder)
            },
            onDelete = {
                actionNote = null
                actions.onRequestDeleteNote(note.relativePath, note.title)
            }
        )
    }

    state.folderDialog?.let { dialog ->
        FolderDialogHost(dialog = dialog, actions = actions)
    }
    state.noteDialog?.let { dialog ->
        NoteDialogHost(dialog = dialog, folders = state.folders, actions = actions)
    }
}

@Composable
private fun NotesListContent(
    notes: List<Note>,
    isLoading: Boolean,
    selectedFolder: String?,
    contentPadding: PaddingValues,
    onOpenNote: (String) -> Unit,
    onAddNote: () -> Unit,
    scrollToTopToken: Int,
    onLongClickNote: (Note) -> Unit
) {
    val listState = rememberLazyListState()
    // 新建笔记或切换文件夹后回到顶部，避免新记录落在当前视口之外
    LaunchedEffect(scrollToTopToken, selectedFolder) {
        if (notes.isNotEmpty()) {
            listState.scrollToItem(0)
        }
    }
    when {
        isLoading && notes.isEmpty() -> {
            NotesLoadingSkeleton(contentPadding = contentPadding)
        }

        notes.isEmpty() -> {
            NotesEmptyState(
                selectedFolder = selectedFolder,
                contentPadding = contentPadding,
                onAddNote = onAddNote
            )
        }

        else -> {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(contentPadding),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(notes, key = { it.relativePath }) { note ->
                    NoteListItem(
                        note = note,
                        showFolder = selectedFolder == null,
                        onClick = { onOpenNote(note.relativePath) },
                        onLongClick = { onLongClickNote(note) },
                        modifier = Modifier.animateItem()
                    )
                }
            }
        }
    }
}

@Composable
private fun NotesLoadingSkeleton(contentPadding: PaddingValues) {
    val transition = rememberInfiniteTransition(label = "notesSkeleton")
    val alpha by transition.animateFloat(
        initialValue = 0.45f,
        targetValue = 0.9f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 850),
            repeatMode = RepeatMode.Reverse
        ),
        label = "skeletonAlpha"
    )
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(contentPadding),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        userScrollEnabled = false
    ) {
        items(4) {
            SkeletonNoteCard(alpha = alpha)
        }
    }
}

@Composable
private fun SkeletonNoteCard(alpha: Float) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            SkeletonBar(
                modifier = Modifier
                    .fillMaxWidth(0.55f)
                    .height(18.dp),
                alpha = alpha
            )
            Spacer(modifier = Modifier.height(10.dp))
            SkeletonBar(
                modifier = Modifier
                    .fillMaxWidth(0.9f)
                    .height(14.dp),
                alpha = alpha
            )
            Spacer(modifier = Modifier.height(6.dp))
            SkeletonBar(
                modifier = Modifier
                    .fillMaxWidth(0.65f)
                    .height(14.dp),
                alpha = alpha
            )
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SkeletonBar(
                    modifier = Modifier
                        .width(64.dp)
                        .height(20.dp),
                    alpha = alpha
                )
                Spacer(modifier = Modifier.weight(1f))
                SkeletonBar(
                    modifier = Modifier
                        .width(48.dp)
                        .height(12.dp),
                    alpha = alpha
                )
            }
        }
    }
}

@Composable
private fun SkeletonBar(modifier: Modifier, alpha: Float) {
    Box(
        modifier = modifier.background(
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = alpha),
            shape = RoundedCornerShape(6.dp)
        )
    )
}

@Composable
private fun NotesEmptyState(
    selectedFolder: String?,
    contentPadding: PaddingValues,
    onAddNote: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(contentPadding)
            .padding(32.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                modifier = Modifier.size(84.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Outlined.Description,
                        contentDescription = null,
                        modifier = Modifier.size(38.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
            Spacer(modifier = Modifier.height(20.dp))
            Text(
                text = if (selectedFolder == null) "还没有笔记" else "「$selectedFolder」里还没有笔记",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = if (selectedFolder == null) {
                    "记录想法、清单或灵感，支持 Markdown 编辑"
                } else {
                    "在这个文件夹里新建一篇 Markdown 笔记吧"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(20.dp))
            Button(onClick = onAddNote) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (selectedFolder == null) "新建第一篇笔记" else "在此文件夹新建笔记"
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
private fun NoteListItem(
    note: Note,
    showFolder: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val timeText = remember(note.lastModified) { formatNoteTime(note.lastModified) }
    Card(
            modifier = Modifier
                .fillMaxWidth()
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = onLongClick
                ),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = note.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (note.isPinned) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.Default.PushPin,
                            contentDescription = "已置顶",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                if (note.preview.isNotBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = note.preview,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (showFolder) {
                        FolderTag(folder = note.folder ?: "未分类")
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    Text(
                        text = timeText,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
}

@Composable
private fun FolderTag(folder: String) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.Folder,
                contentDescription = null,
                modifier = Modifier.size(12.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = folder,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 120.dp)
            )
        }
    }
}

private val timeOfDayFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

private fun formatNoteTime(timeMillis: Long): String {
    val zone = ZoneId.systemDefault()
    val dateTime = Instant.ofEpochMilli(timeMillis).atZone(zone)
    val today = Instant.now().atZone(zone).toLocalDate()
    val date = dateTime.toLocalDate()
    return when {
        date == today -> "今天 ${dateTime.format(timeOfDayFormatter)}"
        date == today.minusDays(1) -> "昨天 ${dateTime.format(timeOfDayFormatter)}"
        date.year == today.year -> "${date.monthValue}月${date.dayOfMonth}日"
        else -> "${date.year}年${date.monthValue}月${date.dayOfMonth}日"
    }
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
                allNotesCount = 3,
                folders = listOf(NoteFolder("工作", noteCount = 1), NoteFolder("生活", noteCount = 1)),
                notes = listOf(
                    Note(
                        title = "未命名笔记",
                        folder = null,
                        lastModified = now,
                        relativePath = "未命名笔记.md",
                        preview = "记录想法、清单或灵感，支持 Markdown 编辑。"
                    ),
                    Note(
                        title = "周报",
                        folder = "工作",
                        lastModified = now - 3_600_000,
                        relativePath = "工作/周报.md",
                        preview = "本周完成了笔记列表优化、全文搜索索引设置与 Git 冲突处理。"
                    ),
                    Note(
                        title = "购物清单",
                        folder = "生活",
                        lastModified = now - 7_200_000,
                        relativePath = "生活/购物清单.md",
                        preview = "牛奶、鸡蛋、面包、咖啡豆"
                    )
                )
            ),
            actions = NotesActions()
        )
    }
}
