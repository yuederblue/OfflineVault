package com.example.passwordmanager.ui.auth

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.passwordmanager.ui.components.VaultDial
import com.example.passwordmanager.ui.theme.LocalVaultPalette
import com.example.passwordmanager.ui.theme.VaultEasing
import com.example.passwordmanager.ui.theme.vaultFieldColors
import kotlinx.coroutines.launch

/** 拨盘区域：占满剩余高度，键盘弹出时跟着缩小 */
@Composable
private fun DialArea(rotation: Float, modifier: Modifier = Modifier) {
    Box(modifier = modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        VaultDial(
            rotation = rotation,
            modifier = Modifier
                .sizeIn(maxWidth = 216.dp, maxHeight = 216.dp)
                .fillMaxHeight(0.82f)
                .aspectRatio(1f, matchHeightConstraintsFirst = true)
        )
    }
}

@Composable
private fun PasswordField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    visible: Boolean,
    onToggleVisible: (() -> Unit)?,
    imeAction: ImeAction,
    onDone: () -> Unit = {}
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = imeAction),
        keyboardActions = KeyboardActions(onDone = { onDone() }),
        trailingIcon = if (onToggleVisible == null) null else {
            {
                IconButton(onClick = onToggleVisible) {
                    Icon(
                        if (visible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                        contentDescription = if (visible) "隐藏密码" else "显示密码",
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        },
        shape = MaterialTheme.shapes.medium,
        colors = vaultFieldColors()
    )
}

@Composable
private fun PrimaryAction(text: String, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp),
        shape = MaterialTheme.shapes.medium,
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary
        )
    ) {
        Text(text, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun AuthHeader(title: String, subtitle: String) {
    Column(Modifier.fillMaxWidth()) {
        Text(
            text = title,
            style = MaterialTheme.typography.displaySmall,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun InlineMessage(message: String?) {
    if (!message.isNullOrBlank()) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error
        )
    }
}

@Composable
fun LockedScreenContent(
    canUseBiometric: Boolean,
    lockMessage: String?,
    onUnlockByPassword: (String) -> Unit,
    onUnlockByBiometric: () -> Unit,
    onForgotPassword: (() -> Unit)? = null
) {
    var password by remember { mutableStateOf("") }
    var visible by remember { mutableStateOf(false) }
    val rotation = remember { Animatable(-48f) }
    val scope = rememberCoroutineScope()

    // 进入时拨盘转回零位
    LaunchedEffect(Unit) {
        rotation.animateTo(0f, tween(durationMillis = 700, easing = VaultEasing))
    }
    // 出现错误提示时拨盘回弹一下
    LaunchedEffect(lockMessage) {
        if (!lockMessage.isNullOrBlank()) {
            rotation.animateTo(rotation.value - 14f, tween(140, easing = VaultEasing))
            rotation.animateTo(0f, tween(420, easing = VaultEasing))
        }
    }

    fun submitPassword() {
        if (password.isEmpty()) {
            // 空密码不转拨盘，只提示
            onUnlockByPassword(password)
            return
        }
        scope.launch {
            rotation.animateTo(rotation.value + 72f, tween(420, easing = VaultEasing))
        }
        onUnlockByPassword(password)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = 24.dp)
    ) {
        DialArea(rotation = rotation.value, modifier = Modifier.weight(1f))

        AuthHeader(title = "离线保险库", subtitle = "密码只保存在这台手机上，不经过网络")
        Spacer(Modifier.height(24.dp))

        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            PasswordField(
                value = password,
                onValueChange = { password = it },
                label = "主密码",
                visible = visible,
                onToggleVisible = { visible = !visible },
                imeAction = ImeAction.Done,
                onDone = { submitPassword() }
            )
            InlineMessage(lockMessage)
            PrimaryAction(text = "解锁", onClick = { submitPassword() })
            if (canUseBiometric) {
                OutlinedButton(
                    onClick = onUnlockByBiometric,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.onSurface
                    )
                ) {
                    Icon(
                        Icons.Rounded.Fingerprint,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = LocalVaultPalette.current.muted
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("用指纹解锁", style = MaterialTheme.typography.labelLarge)
                }
            }
            if (onForgotPassword != null) {
                TextButton(
                    onClick = onForgotPassword,
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                ) {
                    Text(
                        "忘记主密码？",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
fun SetupMasterScreenContent(
    message: String?,
    onSubmit: (String, String) -> Unit
) {
    var pass by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var visible by remember { mutableStateOf(false) }
    val rotation = remember { Animatable(-48f) }

    LaunchedEffect(Unit) {
        rotation.animateTo(0f, tween(durationMillis = 700, easing = VaultEasing))
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = 24.dp)
    ) {
        DialArea(rotation = rotation.value, modifier = Modifier.weight(1f))

        AuthHeader(title = "设置主密码", subtitle = "用来加密这台手机上的密码库，请务必记牢")
        Spacer(Modifier.height(24.dp))

        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            PasswordField(
                value = pass,
                onValueChange = { pass = it },
                label = "主密码",
                visible = visible,
                onToggleVisible = { visible = !visible },
                imeAction = ImeAction.Next
            )
            PasswordField(
                value = confirm,
                onValueChange = { confirm = it },
                label = "再输入一次",
                visible = visible,
                onToggleVisible = null,
                imeAction = ImeAction.Done,
                onDone = { onSubmit(pass, confirm) }
            )
            InlineMessage(message)
            PrimaryAction(text = "创建并解锁", onClick = { onSubmit(pass, confirm) })
        }
        Spacer(Modifier.height(32.dp))
    }
}
