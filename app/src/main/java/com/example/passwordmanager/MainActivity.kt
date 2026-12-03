package com.example.passwordmanager

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.VpnKey
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.passwordmanager.data.CustomFieldDraft
import com.example.passwordmanager.data.model.VaultItem
import com.example.passwordmanager.security.BiometricUnlockManager
import com.example.passwordmanager.ui.AppViewModel
import com.example.passwordmanager.ui.LockState
import com.example.passwordmanager.ui.auth.LockedScreenContent
import com.example.passwordmanager.ui.auth.SetupMasterScreenContent
import com.example.passwordmanager.ui.components.BackupPasswordDialog
import com.example.passwordmanager.ui.components.ChangePasswordDialog
import com.example.passwordmanager.ui.screens.ItemEditorScreen
import com.example.passwordmanager.ui.screens.SettingsScreen
import com.example.passwordmanager.ui.screens.VaultHomeScreen
import com.example.passwordmanager.ui.theme.LocalVaultPalette
import com.example.passwordmanager.ui.theme.OfflineVaultTheme
import kotlinx.coroutines.launch

class MainActivity : FragmentActivity() {
    private val viewModel: AppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // If previous launch crashed, redirect to a plain-Android crash report screen
        val pending = VaultApp.pendingCrashLog
        if (pending != null) {
            startActivity(
                Intent(this, CrashReportActivity::class.java)
                    .putExtra(CrashReportActivity.EXTRA_LOG, pending)
            )
            finish()
            return
        }

        try {
            setContent {
                OfflineVaultTheme {
                    OfflineVaultApp(viewModel = viewModel, activity = this)
                }
            }
        } catch (e: Throwable) {
            val log = "onCreate setContent crash:\n${android.util.Log.getStackTraceString(e)}"
            java.io.File(filesDir, VaultApp.CRASH_LOG_NAME).writeText(log)
            startActivity(
                Intent(this, CrashReportActivity::class.java)
                    .putExtra(CrashReportActivity.EXTRA_LOG, log)
            )
            finish()
        }
    }

    override fun onPause() {
        super.onPause()
        viewModel.markUserActive()
    }

    override fun onResume() {
        super.onResume()
        viewModel.lockIfTimedOut()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OfflineVaultApp(
    viewModel: AppViewModel,
    activity: FragmentActivity
) {
    val lockState by viewModel.lockState.collectAsStateWithLifecycle()
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val executor = remember { ContextCompat.getMainExecutor(activity) }
    val biometricManager = remember { BiometricUnlockManager(activity, executor) }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) viewModel.exportToUri(uri)
    }
    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.importFromUri(uri)
    }

    LaunchedEffect(ui.message, lockState) {
        val message = ui.message ?: return@LaunchedEffect
        if (lockState is LockState.Unlocked) {
            scope.launch { snackbarHostState.showSnackbar(message) }
            viewModel.clearMessage()
        }
    }

    // 在锁定页选了「忘记主密码」：指纹验证并解锁后，直接打开重设主密码
    var resetAfterUnlock by remember { mutableStateOf(false) }

    when (lockState) {
        LockState.Checking -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(28.dp),
                    color = MaterialTheme.colorScheme.primary,
                    strokeWidth = 2.dp
                )
            }
        }

        LockState.SetupMaster -> SetupMasterScreenContent(
            message = ui.message,
            onSubmit = { pass, confirm -> viewModel.createMasterPassword(pass, confirm) }
        )

        LockState.Locked -> LockedScreenContent(
            canUseBiometric = biometricManager.canUseBiometric(),
            lockMessage = ui.message,
            onUnlockByPassword = viewModel::unlockWithPassword,
            onUnlockByBiometric = {
                biometricManager.prompt(
                    onSuccess = { viewModel.unlockWithBiometric() },
                    onError = { viewModel.showMessage(it) }
                )
            },
            onForgotPassword = if (biometricManager.canUseBiometric() && viewModel.canResetWithBiometric()) {
                {
                    biometricManager.prompt(
                        title = "验证身份",
                        subtitle = "验证通过后会解锁，并让你设置新的主密码",
                        onSuccess = {
                            viewModel.markBiometricVerified()
                            resetAfterUnlock = true
                            viewModel.unlockWithBiometric()
                        },
                        onError = { viewModel.showMessage(it) }
                    )
                }
            } else {
                null
            }
        )

        LockState.Unlocked -> {
            var tab by remember { mutableStateOf(Tab.Vault) }
            var editingItem by remember { mutableStateOf<VaultItem?>(null) }
            var showEditor by remember { mutableStateOf(false) }
            var showImportConfirm by remember { mutableStateOf(false) }
            var pendingBackup by remember { mutableStateOf<BackupAction?>(null) }
            var showChangePassword by remember { mutableStateOf(false) }
            var changePasswordError by remember { mutableStateOf<String?>(null) }
            var changePasswordBusy by remember { mutableStateOf(false) }
            var changePasswordResetMode by remember { mutableStateOf(false) }

            LaunchedEffect(resetAfterUnlock) {
                if (resetAfterUnlock) {
                    resetAfterUnlock = false
                    tab = Tab.Settings
                    changePasswordError = null
                    changePasswordResetMode = true
                    showChangePassword = true
                }
            }
            var editorDrafts by remember { mutableStateOf<List<CustomFieldDraft>>(emptyList()) }
            var editorKey by remember { mutableStateOf(0) }

            BackHandler(enabled = showEditor) {
                showEditor = false
            }

            if (showEditor) {
                ItemEditorScreen(
                    item = editingItem,
                    initialDrafts = editorDrafts,
                    editorKey = editorKey,
                    onSave = { id, title, account, password, note, accent, drafts ->
                        viewModel.saveItem(id, title, account, password, note, accent, drafts)
                        showEditor = false
                    },
                    onBack = { showEditor = false }
                )
            } else {
                Scaffold(
                    containerColor = MaterialTheme.colorScheme.background,
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    bottomBar = {
                        Column {
                            HorizontalDivider(
                                thickness = 1.dp,
                                color = LocalVaultPalette.current.hairline
                            )
                            NavigationBar(
                                containerColor = MaterialTheme.colorScheme.background,
                                tonalElevation = 0.dp
                            ) {
                                Tab.entries.forEach { current ->
                                    NavigationBarItem(
                                        selected = tab == current,
                                        onClick = { tab = current },
                                        icon = {
                                            Icon(
                                                imageVector = when (current) {
                                                    Tab.Vault -> Icons.Rounded.VpnKey
                                                    Tab.Settings -> Icons.Rounded.Settings
                                                },
                                                contentDescription = null,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        },
                                        label = { Text(current.title, style = MaterialTheme.typography.labelMedium) },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = MaterialTheme.colorScheme.primary,
                                            selectedTextColor = MaterialTheme.colorScheme.onSurface,
                                            indicatorColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                            unselectedIconColor = LocalVaultPalette.current.muted,
                                            unselectedTextColor = LocalVaultPalette.current.muted
                                        )
                                    )
                                }
                            }
                        }
                    }
                ) { padding ->
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(padding)
                    ) {
                        when (tab) {
                            Tab.Vault -> VaultHomeScreen(
                                items = ui.items,
                                onAdd = {
                                    editingItem = null
                                    editorDrafts = emptyList()
                                    editorKey++
                                    showEditor = true
                                },
                                onEdit = { item ->
                                    editingItem = item
                                    scope.launch {
                                        editorDrafts = viewModel.getEditorDrafts(item.id)
                                        editorKey++
                                        showEditor = true
                                    }
                                },
                                onDeleteConfirmed = { item -> viewModel.deleteItem(item) }
                            )

                            Tab.Settings -> SettingsScreen(
                                onExport = {
                                    if (viewModel.hasBackupPassword()) {
                                        exportLauncher.launch(backupFileName())
                                    } else {
                                        pendingBackup = BackupAction.Export
                                    }
                                },
                                onImport = {
                                    if (viewModel.hasBackupPassword()) {
                                        showImportConfirm = true
                                    } else {
                                        pendingBackup = BackupAction.Import
                                    }
                                },
                                onChangePassword = {
                                    changePasswordError = null
                                    changePasswordResetMode = false
                                    showChangePassword = true
                                },
                                onLock = viewModel::lockNow
                            )
                        }
                    }
                }
            }

            if (showChangePassword) {
                ChangePasswordDialog(
                    error = changePasswordError,
                    busy = changePasswordBusy,
                    resetMode = changePasswordResetMode,
                    onForgotOld = if (biometricManager.canUseBiometric() && viewModel.canResetWithBiometric()) {
                        {
                            biometricManager.prompt(
                                title = "验证身份",
                                subtitle = "验证通过后可以不填原密码，直接设置新的主密码",
                                onSuccess = {
                                    viewModel.markBiometricVerified()
                                    changePasswordError = null
                                    changePasswordResetMode = true
                                },
                                onError = { changePasswordError = it }
                            )
                        }
                    } else {
                        null
                    },
                    onSubmit = { oldPassword, newPassword, confirm ->
                        changePasswordBusy = true
                        changePasswordError = null
                        scope.launch {
                            val error = if (changePasswordResetMode) {
                                viewModel.resetMasterPassword(newPassword, confirm)
                            } else {
                                viewModel.changeMasterPassword(oldPassword, newPassword, confirm)
                            }
                            changePasswordBusy = false
                            if (error == null) {
                                showChangePassword = false
                                changePasswordResetMode = false
                            } else {
                                changePasswordError = error
                            }
                        }
                    },
                    onDismiss = {
                        if (!changePasswordBusy) {
                            showChangePassword = false
                            changePasswordResetMode = false
                        }
                    }
                )
            }

            pendingBackup?.let { action ->
                BackupPasswordDialog(
                    verify = viewModel::provideBackupPassword,
                    onVerified = {
                        pendingBackup = null
                        when (action) {
                            BackupAction.Export -> {
                                exportLauncher.launch(backupFileName())
                            }
                            BackupAction.Import -> {
                                showImportConfirm = true
                            }
                        }
                    },
                    onDismiss = { pendingBackup = null }
                )
            }

            if (showImportConfirm) {
                AlertDialog(
                    onDismissRequest = { showImportConfirm = false },
                    title = { Text("从备份恢复？") },
                    text = {
                        Text("恢复会用备份文件覆盖现在的密码库。开始前会自动把当前数据另存一份备份")
                    },
                    dismissButton = {
                        TextButton(onClick = { showImportConfirm = false }) {
                            Text("取消")
                        }
                    },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                showImportConfirm = false
                                importLauncher.launch(arrayOf("application/json", "text/plain"))
                            }
                        ) {
                            Text("选择备份文件")
                        }
                    }
                )
            }
        }
    }
}

private enum class BackupAction { Export, Import }

private fun backupFileName(): String {
    val stamp = java.text.SimpleDateFormat("yyyyMMdd-HHmm", java.util.Locale.US).format(java.util.Date())
    return "OfflineVault-backup-$stamp.json"
}

private enum class Tab(val title: String) {
    Vault("密码库"),
    Settings("设置")
}
