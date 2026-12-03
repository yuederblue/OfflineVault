package com.example.passwordmanager.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.passwordmanager.data.model.VaultItem
import com.example.passwordmanager.ui.components.ScreenHeader
import com.example.passwordmanager.ui.theme.LocalVaultPalette
import com.example.passwordmanager.ui.theme.MonoMeta

@Composable
fun VaultHomeScreen(
    items: List<VaultItem>,
    onAdd: () -> Unit,
    onEdit: (VaultItem) -> Unit,
    onDeleteConfirmed: (VaultItem) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var pendingDelete by remember { mutableStateOf<VaultItem?>(null) }
    val palette = LocalVaultPalette.current
    val cs = MaterialTheme.colorScheme

    val filtered = remember(items, query) {
        val q = query.trim()
        if (q.isEmpty()) items
        else items.filter {
            it.account.contains(q, ignoreCase = true) ||
                it.title.contains(q, ignoreCase = true)
        }
    }

    Scaffold(
        containerColor = cs.background,
        topBar = {
            ScreenHeader(title = "密码库") {
                Text(
                    text = "${items.size} 条",
                    style = MonoMeta,
                    color = palette.muted
                )
            }
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = onAdd,
                shape = MaterialTheme.shapes.large,
                containerColor = cs.primary,
                contentColor = cs.onPrimary,
                elevation = FloatingActionButtonDefaults.elevation(
                    defaultElevation = 2.dp,
                    pressedElevation = 2.dp,
                    focusedElevation = 2.dp,
                    hoveredElevation = 2.dp
                )
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "新增密码")
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp)
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("搜索") },
                leadingIcon = {
                    Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                },
                trailingIcon = if (query.isEmpty()) null else {
                    {
                        IconButton(onClick = { query = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = "清除搜索", modifier = Modifier.size(18.dp))
                        }
                    }
                },
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = cs.surfaceContainerHigh,
                    unfocusedContainerColor = cs.surfaceContainerHigh,
                    focusedBorderColor = palette.hairline,
                    unfocusedBorderColor = Color.Transparent,
                    cursorColor = cs.primary,
                    focusedLeadingIconColor = cs.onSurfaceVariant,
                    unfocusedLeadingIconColor = palette.muted,
                    focusedTrailingIconColor = palette.muted,
                    unfocusedTrailingIconColor = palette.muted,
                    focusedPlaceholderColor = palette.muted,
                    unfocusedPlaceholderColor = palette.muted
                )
            )
            Spacer(Modifier.height(16.dp))

            if (filtered.isEmpty()) {
                EmptyState(
                    title = if (query.isBlank()) "还没有保存密码" else "没有找到「${query.trim()}」",
                    hint = if (query.isBlank()) "点右下角的加号添加第一条" else "试试标题或账号里的其他字",
                    modifier = Modifier.weight(1f)
                )
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 96.dp)
                ) {
                    items(filtered, key = { it.id }) { item ->
                        VaultRow(
                            item = item,
                            onClick = { onEdit(item) },
                            onDelete = { pendingDelete = item }
                        )
                    }
                }
            }
        }
    }

    pendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("删除这条密码？") },
            text = { Text("「${target.title}」会被永久删除，无法恢复") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteConfirmed(target)
                        pendingDelete = null
                    }
                ) {
                    Text("删除", color = cs.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text("取消", color = cs.onSurface)
                }
            }
        )
    }
}

@Composable
private fun EmptyState(title: String, hint: String, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = 96.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(4.dp))
            Text(
                hint,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun VaultRow(
    item: VaultItem,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val palette = LocalVaultPalette.current
    val hasAccent = item.accentColorArgb != 0
    val accent = Color(item.accentColorArgb)
    val shape = MaterialTheme.shapes.large

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(cs.surfaceContainerLow)
            .clickable(onClick = onClick)
            .padding(start = 12.dp, end = 4.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // 首字方块：条目的标记颜色只出现在这里
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(if (hasAccent) accent.copy(alpha = 0.16f) else cs.surfaceContainerHigh),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = item.title.trim().firstOrNull()?.uppercase() ?: "·",
                style = MaterialTheme.typography.titleMedium,
                color = if (hasAccent) accent else cs.onSurfaceVariant
            )
        }

        Spacer(Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                item.title.ifBlank { "未命名" },
                style = MaterialTheme.typography.titleMedium,
                color = cs.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (item.account.isNotBlank()) {
                Text(
                    item.account,
                    style = MaterialTheme.typography.bodyMedium,
                    color = cs.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        IconButton(onClick = onDelete) {
            Icon(
                Icons.Rounded.DeleteOutline,
                contentDescription = "删除",
                tint = palette.muted,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
