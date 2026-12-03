package com.example.passwordmanager.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.passwordmanager.data.CustomFieldDraft
import com.example.passwordmanager.data.model.VaultItem
import com.example.passwordmanager.ui.components.AccentColorPicker
import com.example.passwordmanager.ui.components.ScreenHeader
import com.example.passwordmanager.ui.theme.LocalVaultPalette
import com.example.passwordmanager.ui.theme.vaultFieldColors

@Composable
private fun Section(
    title: String,
    hint: String? = null,
    action: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (hint != null) {
                    Text(
                        hint,
                        style = MaterialTheme.typography.bodySmall,
                        color = LocalVaultPalette.current.muted
                    )
                }
            }
            if (action != null) action()
        }
        content()
    }
}

@Composable
fun ItemEditorScreen(
    item: VaultItem?,
    initialDrafts: List<CustomFieldDraft>,
    editorKey: Any,
    onSave: (Long?, String, String, String, String, Int, List<CustomFieldDraft>) -> Unit,
    onBack: () -> Unit
) {
    var title by remember(editorKey) { mutableStateOf(item?.title.orEmpty()) }
    var account by remember(editorKey) { mutableStateOf(item?.account.orEmpty()) }
    var password by remember(editorKey) { mutableStateOf(item?.password.orEmpty()) }
    var note by remember(editorKey) { mutableStateOf(item?.note.orEmpty()) }
    var accentArgb by remember(editorKey) { mutableStateOf(item?.accentColorArgb ?: 0) }
    var passwordVisible by remember(editorKey) { mutableStateOf(false) }
    val pageScroll = rememberScrollState()
    val cs = MaterialTheme.colorScheme
    val palette = LocalVaultPalette.current
    val fieldColors = vaultFieldColors()

    val rows: SnapshotStateList<CustomFieldDraft> = remember(editorKey) { mutableStateListOf() }

    LaunchedEffect(editorKey, initialDrafts) {
        rows.clear()
        if (initialDrafts.isNotEmpty()) {
            rows.addAll(initialDrafts)
        }
    }

    Scaffold(
        containerColor = cs.background,
        topBar = {
            ScreenHeader(
                title = if (item == null) "新增密码" else "编辑密码",
                leading = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "返回",
                            tint = cs.onSurface
                        )
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(pageScroll)
                .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(32.dp)
        ) {
            Section(title = "基本信息") {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("标题") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    colors = fieldColors
                )
                OutlinedTextField(
                    value = account,
                    onValueChange = { account = it },
                    label = { Text("账号") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    colors = fieldColors
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("密码") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    colors = fieldColors,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(fontFamily = FontFamily.Monospace),
                    visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { passwordVisible = !passwordVisible }) {
                            Icon(
                                if (passwordVisible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = if (passwordVisible) "隐藏密码" else "显示密码",
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("备注") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    colors = fieldColors
                )
            }

            Section(title = "标记颜色", hint = "显示在列表里这一条的首字上") {
                AccentColorPicker(accentArgb = accentArgb, onAccentArgbChange = { accentArgb = it })
            }

            Section(
                title = "自定义字段",
                hint = "只用于这一条记录",
                action = {
                    TextButton(
                        onClick = { rows.add(CustomFieldDraft(name = "", required = false, value = "")) }
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("添加字段", style = MaterialTheme.typography.labelLarge)
                    }
                }
            ) {
                rows.forEachIndexed { index, draft ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(MaterialTheme.shapes.large)
                            .background(cs.surfaceContainerLow)
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = draft.name,
                                onValueChange = { rows[index] = draft.copy(name = it) },
                                label = { Text("字段名") },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                                shape = MaterialTheme.shapes.medium,
                                colors = fieldColors
                            )
                            IconButton(onClick = { rows.removeAt(index) }) {
                                Icon(
                                    Icons.Rounded.Close,
                                    contentDescription = "删除字段",
                                    tint = palette.muted,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        OutlinedTextField(
                            value = draft.value,
                            onValueChange = { rows[index] = draft.copy(value = it) },
                            label = { Text("内容") },
                            modifier = Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.medium,
                            colors = fieldColors
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = draft.required,
                                onCheckedChange = { checked -> rows[index] = draft.copy(required = checked) },
                                colors = CheckboxDefaults.colors(
                                    checkedColor = cs.primary,
                                    checkmarkColor = cs.onPrimary,
                                    uncheckedColor = palette.muted
                                )
                            )
                            Text(
                                "必填",
                                style = MaterialTheme.typography.bodyMedium,
                                color = cs.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            Button(
                onClick = {
                    onSave(item?.id, title, account, password, note, accentArgb, rows.toList())
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = MaterialTheme.shapes.medium,
                colors = ButtonDefaults.buttonColors(
                    containerColor = cs.primary,
                    contentColor = cs.onPrimary
                )
            ) {
                Text("保存", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}
