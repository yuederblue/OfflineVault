package com.example.passwordmanager.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.passwordmanager.data.CustomFieldDraft
import com.example.passwordmanager.data.VaultRepository
import com.example.passwordmanager.data.db.AppDatabase
import com.example.passwordmanager.data.model.VaultItem
import com.example.passwordmanager.export.ImportPayload
import com.example.passwordmanager.export.JsonExportService
import com.example.passwordmanager.security.MasterKeyManager
import android.util.Log
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val TAG = "OfflineVault"

class AppViewModel(application: Application) : AndroidViewModel(application) {
    private val context = application.applicationContext
    private val masterKeyManager = MasterKeyManager(context)
    private val exportService = JsonExportService()

    private var repository: VaultRepository? = null
    private var syncJob: Job? = null
    private var cachedPassphrase: ByteArray? = null
    private var cachedMasterPassword: String? = null
    private var lastActiveAt = System.currentTimeMillis()
    /** 最近一次指纹/锁屏凭据验证通过的时间，重设主密码只在验证后 2 分钟内有效 */
    private var biometricVerifiedAt = 0L

    private val _lockState = MutableStateFlow<LockState>(LockState.Checking)
    val lockState: StateFlow<LockState> = _lockState.asStateFlow()

    private val _ui = MutableStateFlow(AppUiState())
    val ui: StateFlow<AppUiState> = _ui.asStateFlow()

    init {
        _lockState.value = if (masterKeyManager.hasMasterPassword()) LockState.Locked else LockState.SetupMaster
    }

    fun createMasterPassword(password: String, confirmPassword: String) {
        if (password != confirmPassword) {
            _ui.update { it.copy(message = "两次主密码不一致") }
            return
        }
        val ok = masterKeyManager.createMasterPassword(password)
        if (!ok) {
            _ui.update { it.copy(message = "创建失败，密码至少 6 位") }
            return
        }
        unlockWithPassword(password)
    }

    fun unlockWithPassword(password: String) {
        if (password.isEmpty()) {
            _ui.update { it.copy(message = "请输入主密码") }
            return
        }
        if (!masterKeyManager.verifyMasterPassword(password)) {
            _ui.update { it.copy(message = "主密码错误") }
            return
        }
        cachedMasterPassword = password
        val passphrase = masterKeyManager.resolveDatabasePassphrase(password)
        unlockWithPassphrase(passphrase)
    }

    fun unlockWithBiometric() {
        val passphrase = cachedPassphrase ?: masterKeyManager.getPersistedDatabasePassphraseForBiometric()
        if (passphrase == null) {
            _ui.update { it.copy(message = "请先用主密码解锁一次") }
            return
        }
        unlockWithPassphrase(passphrase)
    }

    fun markUserActive() {
        lastActiveAt = System.currentTimeMillis()
    }

    fun lockIfTimedOut(timeoutMs: Long = 3 * 60 * 1000L) {
        val delta = System.currentTimeMillis() - lastActiveAt
        if (_lockState.value is LockState.Unlocked && delta >= timeoutMs) {
            lockNow()
        }
    }

    fun lockNow() {
        _lockState.value = LockState.Locked
    }

    fun saveItem(
        itemId: Long?,
        title: String,
        account: String,
        password: String,
        note: String,
        accentColorArgb: Int,
        customFields: List<CustomFieldDraft>
    ) {
        viewModelScope.launch {
            if (title.isBlank() || account.isBlank() || password.isBlank()) {
                _ui.update { it.copy(message = "标题、账号、密码不能为空") }
                return@launch
            }
            val invalidName = customFields.any { it.name.isBlank() && (it.required || it.value.isNotBlank()) }
            if (invalidName) {
                _ui.update { it.copy(message = "自定义列名称不能为空（可删除空行）") }
                return@launch
            }
            val requiredMissing = customFields.any { it.required && it.name.isNotBlank() && it.value.isBlank() }
            if (requiredMissing) {
                _ui.update { it.copy(message = "请填写所有必填自定义列") }
                return@launch
            }
            val rows = customFields.filter { it.name.isNotBlank() }
            repository?.saveItem(itemId, title, account, password, note, accentColorArgb, rows)
            _ui.update { it.copy(message = "已保存") }
        }
    }

    fun deleteItem(item: VaultItem) {
        viewModelScope.launch {
            repository?.deleteItem(item)
            _ui.update { it.copy(message = "已删除") }
        }
    }

    fun clearMessage() {
        _ui.update { it.copy(message = null) }
    }

    fun showMessage(message: String) {
        _ui.update { it.copy(message = message) }
    }

    suspend fun getEditorDrafts(itemId: Long): List<CustomFieldDraft> {
        return repository?.getEditorDrafts(itemId).orEmpty()
    }

    /**
     * 修改主密码。成功返回 null，失败返回给用户看的原因。
     * 数据库密钥不变，所以已解锁的数据库和指纹解锁都不受影响。
     */
    suspend fun changeMasterPassword(oldPassword: String, newPassword: String, confirm: String): String? {
        if (newPassword.length < 6) return "新密码至少 6 位"
        if (newPassword != confirm) return "两次输入的新密码不一致"
        if (newPassword == oldPassword) return "新密码不能和原密码相同"
        val error = try {
            withContext(Dispatchers.Default) {
                when {
                    !masterKeyManager.verifyMasterPassword(oldPassword) -> "原密码不正确"
                    !masterKeyManager.changeMasterPassword(oldPassword, newPassword) -> "保存失败，请重试"
                    else -> null
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "change master password failed", e)
            "修改失败：${describeError(e)}"
        }
        if (error == null) {
            cachedMasterPassword = newPassword
            _ui.update { it.copy(message = "主密码已修改。之前导出的备份仍要用原来的密码恢复") }
        }
        return error
    }

    fun markBiometricVerified() {
        biometricVerifiedAt = System.currentTimeMillis()
    }

    /** 这台手机上是否有指纹解锁用的数据库密钥（有才能在忘记主密码时重设） */
    fun canResetWithBiometric(): Boolean =
        cachedPassphrase != null || masterKeyManager.getPersistedDatabasePassphraseForBiometric() != null

    /** 忘记主密码时重设。成功返回 null，失败返回原因 */
    suspend fun resetMasterPassword(newPassword: String, confirm: String): String? {
        if (newPassword.length < 6) return "新密码至少 6 位"
        if (newPassword != confirm) return "两次输入的新密码不一致"
        if (System.currentTimeMillis() - biometricVerifiedAt > 2 * 60 * 1000L) {
            return "身份验证已过期，请重新验证"
        }
        val dbPassphrase = cachedPassphrase
            ?: masterKeyManager.getPersistedDatabasePassphraseForBiometric()
            ?: return "这台手机上没有指纹解锁记录，无法重设"
        val error = try {
            withContext(Dispatchers.Default) {
                if (masterKeyManager.resetMasterPassword(dbPassphrase, newPassword)) null else "保存失败，请重试"
            }
        } catch (e: Exception) {
            Log.e(TAG, "reset master password failed", e)
            "重设失败：${describeError(e)}"
        }
        if (error == null) {
            cachedMasterPassword = newPassword
            biometricVerifiedAt = 0L
            _ui.update { it.copy(message = "主密码已重设。之前导出的备份需要用原来的密码恢复") }
        }
        return error
    }

    /** 备份需要用主密码加密；用指纹解锁时手里没有主密码，要先让用户输入一次 */
    fun hasBackupPassword(): Boolean = cachedMasterPassword != null

    fun provideBackupPassword(password: String): Boolean {
        if (!masterKeyManager.verifyMasterPassword(password)) return false
        cachedMasterPassword = password
        return true
    }

    fun exportToUri(uri: android.net.Uri) {
        viewModelScope.launch {
            _ui.update { it.copy(message = "正在导出…") }
            runCatching {
                val repo = repository ?: error("密码库还没有解锁")
                val pwd = cachedMasterPassword ?: error("需要先输入主密码")
                // 每条记录要做两次 PBKDF2，放到后台线程，避免卡住界面
                withContext(Dispatchers.IO) {
                    val payload = repo.buildExportPayloadV2()
                    exportService.export(context.contentResolver, uri, payload, pwd)
                    payload.items.size
                }
            }.onSuccess { count ->
                _ui.update { it.copy(message = "已导出 $count 条，账号和密码已加密") }
            }.onFailure { e ->
                Log.e(TAG, "export failed", e)
                _ui.update { it.copy(message = "导出失败：${describeError(e)}") }
            }
        }
    }

    fun importFromUri(uri: android.net.Uri) {
        viewModelScope.launch {
            _ui.update { it.copy(message = "正在恢复…") }
            runCatching {
                val repo = repository ?: error("密码库还没有解锁")
                val pwd = cachedMasterPassword ?: error("需要先输入主密码")
                withContext(Dispatchers.IO) {
                    val backupFile = backupCurrentData(repo, pwd)
                    when (val parsed = exportService.importPayload(context.contentResolver, uri, pwd)) {
                        is ImportPayload.V1 -> repo.importFromPayloadV1(parsed.payload)
                        is ImportPayload.V2 -> repo.importFromPayloadV2(parsed.payload)
                    }
                    backupFile.name
                }
            }.onSuccess { name ->
                _ui.update { it.copy(message = "恢复完成。原数据已另存为 $name") }
            }.onFailure { e ->
                Log.e(TAG, "import failed", e)
                _ui.update { it.copy(message = "恢复失败：${describeError(e)}") }
            }
        }
    }

    /** 异常没有 message 时（如 NullPointerException）至少显示类型，方便定位 */
    private fun describeError(e: Throwable): String {
        val root = generateSequence(e) { it.cause }.last()
        val msg = e.message?.takeIf { it.isNotBlank() }
            ?: root.message?.takeIf { it.isNotBlank() }
        val type = (if (msg == e.message) e else root).javaClass.simpleName
        return if (msg != null) "$msg（$type）" else type
    }

    private suspend fun backupCurrentData(repo: VaultRepository, password: String): File {
        val backupDir = File(context.filesDir, "auto_backups").apply { mkdirs() }
        val backupFile = File(backupDir, "pre_import_${System.currentTimeMillis()}.json")
        exportService.exportToFile(backupFile, repo.buildExportPayloadV2(), password)
        return backupFile
    }

    private fun unlockWithPassphrase(passphrase: ByteArray) {
        val db = AppDatabase.getOrCreate(context, passphrase)
        repository = VaultRepository(db)
        cachedPassphrase = passphrase
        masterKeyManager.persistDatabasePassphraseForBiometric(passphrase)
        _lockState.value = LockState.Unlocked
        startSync()
    }

    private fun startSync() {
        syncJob?.cancel()
        syncJob = viewModelScope.launch {
            val repo = repository ?: return@launch
            repo.observeItems().collect { items ->
                _ui.update { it.copy(items = items) }
            }
        }
    }
}

sealed interface LockState {
    data object Checking : LockState
    data object SetupMaster : LockState
    data object Locked : LockState
    data object Unlocked : LockState
}

data class AppUiState(
    val items: List<VaultItem> = emptyList(),
    val message: String? = null
)
