package com.example.passwordmanager.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.passwordmanager.ui.theme.vaultFieldColors

/**
 * 修改主密码。[error] 是上一次提交失败的原因；[busy] 时按钮不可点（PBKDF2 要算几次，可能要一两秒）。
 * [resetMode] 为 true 表示已通过指纹验证、忘记了原密码：不再要求输入原密码。
 * [onForgotOld] 不为 null 时显示「忘记原密码」入口。
 */
@Composable
fun ChangePasswordDialog(
    error: String?,
    busy: Boolean,
    resetMode: Boolean,
    onForgotOld: (() -> Unit)?,
    onSubmit: (oldPassword: String, newPassword: String, confirm: String) -> Unit,
    onDismiss: () -> Unit
) {
    var oldPassword by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var visible by remember { mutableStateOf(false) }
    val transformation = if (visible) VisualTransformation.None else PasswordVisualTransformation()
    val canSubmit = !busy && (resetMode || oldPassword.isNotEmpty()) &&
        newPassword.isNotEmpty() && confirm.isNotEmpty()

    @Composable
    fun Field(value: String, onChange: (String) -> Unit, label: String, imeAction: ImeAction, withToggle: Boolean) {
        OutlinedTextField(
            value = value,
            onValueChange = onChange,
            label = { Text(label) },
            singleLine = true,
            enabled = !busy,
            visualTransformation = transformation,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = imeAction),
            keyboardActions = KeyboardActions(onDone = { if (canSubmit) onSubmit(oldPassword, newPassword, confirm) }),
            trailingIcon = if (withToggle) {
                {
                    IconButton(onClick = { visible = !visible }) {
                        Icon(
                            if (visible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            contentDescription = if (visible) "隐藏密码" else "显示密码",
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            } else null,
            shape = MaterialTheme.shapes.medium,
            colors = vaultFieldColors(),
            modifier = Modifier.fillMaxWidth()
        )
    }

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text(if (resetMode) "重设主密码" else "修改主密码") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (resetMode) {
                    Text(
                        "身份已验证，直接设置新的主密码",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Field(oldPassword, { oldPassword = it }, "原密码", ImeAction.Next, withToggle = true)
                }
                Field(newPassword, { newPassword = it }, "新密码（至少 6 位）", ImeAction.Next, withToggle = resetMode)
                Field(confirm, { confirm = it }, "再输入一次新密码", ImeAction.Done, withToggle = false)
                if (!error.isNullOrBlank()) {
                    Text(error, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
                Text(
                    "密码库里的数据不受影响。修改前导出的备份，恢复时仍要用原来的密码",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (!resetMode && onForgotOld != null) {
                    TextButton(onClick = onForgotOld, enabled = !busy) {
                        Text("忘记原密码？用指纹验证", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSubmit(oldPassword, newPassword, confirm) },
                enabled = canSubmit
            ) {
                Text(if (busy) "正在保存…" else "修改")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !busy) {
                Text("取消", color = MaterialTheme.colorScheme.onSurface)
            }
        }
    )
}
