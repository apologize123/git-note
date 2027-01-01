package com.git.note.ui.screen.notes.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.git.note.data.NoteFolder

/**
 * 左侧文件夹抽屉：
 * - 顶部标题与全部笔记总数
 * - 「全部笔记」（虚拟节点，不可改名/删除）
 * - 各文件夹按名称排序，显示当前文件夹的笔记数量，可选中、重命名、删除
 * - 底部固定「新建文件夹」按钮
 */
@Composable
fun NotesDrawer(
    folders: List<NoteFolder>,
    allNotesCount: Int,
    selectedFolder: String?,
    onSelectFolder: (String?) -> Unit,
    onCreateFolder: () -> Unit,
    onRenameFolder: (String) -> Unit,
    onDeleteFolder: (String) -> Unit
) {
    ModalDrawerSheet {
        Column(modifier = Modifier.fillMaxSize()) {
            // 头部：标题 + 全部笔记总数
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 24.dp, end = 24.dp, top = 24.dp, bottom = 16.dp)
            ) {
                Text(
                    text = "笔记库",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.size(4.dp))
                Text(
                    text = "共 $allNotesCount 篇笔记",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            HorizontalDivider()

            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(vertical = 12.dp)
            ) {
                item(key = "all_notes") {
                    NavigationDrawerItem(
                        label = {
                            Text(
                                text = "全部笔记",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                fontWeight = if (selectedFolder == null) FontWeight.SemiBold else FontWeight.Normal
                            )
                        },
                        selected = selectedFolder == null,
                        onClick = { onSelectFolder(null) },
                        icon = {
                            Icon(
                                imageVector = if (selectedFolder == null) Icons.Default.FolderOpen else Icons.Default.Folder,
                                contentDescription = null
                            )
                        },
                        badge = {
                            DrawerCountBadge(count = allNotesCount)
                        },
                        modifier = Modifier
                            .padding(horizontal = 12.dp)
                            .animateItem()
                    )
                }
                items(folders, key = { it.name }) { folder ->
                    FolderDrawerItem(
                        folder = folder,
                        selected = selectedFolder == folder.name,
                        onSelect = { onSelectFolder(folder.name) },
                        onRename = { onRenameFolder(folder.name) },
                        onDelete = { onDeleteFolder(folder.name) },
                        modifier = Modifier
                            .padding(horizontal = 12.dp)
                            .animateItem()
                    )
                }
                if (folders.isEmpty()) {
                    item(key = "folders_empty") {
                        Text(
                            text = "还没有文件夹，点击下方按钮新建",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp)
                        )
                    }
                }
            }

            HorizontalDivider()
            // 底部固定：新建文件夹（带导航栏安全区）
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                FilledTonalButton(
                    onClick = onCreateFolder,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.CreateNewFolder,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(text = "新建文件夹")
                }
            }
        }
    }
}

@Composable
private fun DrawerCountBadge(count: Int) {
    Text(
        text = count.toString(),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(end = 4.dp)
    )
}

@Composable
private fun FolderDrawerItem(
    folder: NoteFolder,
    selected: Boolean,
    onSelect: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    var menuExpanded by remember { mutableStateOf(false) }

    NavigationDrawerItem(
        label = {
            Text(
                text = folder.name,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
            )
        },
        selected = selected,
        onClick = onSelect,
        icon = {
            Icon(
                imageVector = if (selected) Icons.Default.FolderOpen else Icons.Default.Folder,
                contentDescription = null
            )
        },
        badge = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                DrawerCountBadge(count = folder.noteCount)
                Box {
                    IconButton(
                        onClick = { menuExpanded = true },
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.MoreVert,
                            contentDescription = "「${folder.name}」文件夹操作",
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text(text = "重命名") },
                            leadingIcon = {
                                Icon(imageVector = Icons.Default.Edit, contentDescription = null)
                            },
                            onClick = {
                                menuExpanded = false
                                onRename()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(text = "删除") },
                            leadingIcon = {
                                Icon(imageVector = Icons.Default.Delete, contentDescription = null)
                            },
                            onClick = {
                                menuExpanded = false
                                onDelete()
                            }
                        )
                    }
                }
            }
        },
        modifier = modifier
    )
}
