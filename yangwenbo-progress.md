# Session compaction (2026-04-03)

## Done
- **锁定页**：加大顶部 `weight`、减小底部留白，卡片下移；`imePadding()` 便于键盘弹出时够得到输入区。
- **主流程 UI**：`VaultHomeScreen`（搜索条、卡片列表、FAB、列表 `contentPadding`）、`SettingsScreen`（卡片分区+图标）、`ItemEditorScreen`（分区卡片 + **`AccentColorPicker`** 替代文字色块）。
- **编译**：`AccentColorPicker` 中 `pointerInput` 的 `size` 为 `IntSize`，将错误的 `size.minDimension` 改为 `min(width,height)*0.12f`。
- **发布**：`app/build.gradle.kts` `versionCode=3` / `versionName=1.2`，`release` 使用 **debug 签名**便于直装；`assembleRelease` 成功。
- **产物**：`dist/OfflineVault-v1.2-release.apk`（约 60.7 MB）。

## 文案
- 锁定页按钮已为「密码」「指纹」（沿用 `AuthScreens.kt`）。

## 后续可选
- 上架前改为正式 `signingConfigs.release` + 混淆/R8。
- 锁定页若仍偏高，可继续调 `Spacer(weight)` 或改为 `Box` + `align(BottomCenter)` 固定底区。

## Session compaction (2026-04-16)
- **解锁体验**：锁定页新增 `lockMessage` 内联提示；`MainActivity` 仅在 `Unlocked` 态用 snackbar 并清消息，避免锁屏态提示被吞。
- **指纹冷启动解锁**：`MasterKeyManager` 新增持久化 `db passphrase`（`EncryptedSharedPreferences`）；`unlockWithBiometric()` 可读取持久化密钥，无需先输一次主密码。
- **错误透出**：`BiometricUnlockManager.prompt` 的 `onError` 已回传到 `viewModel.showMessage(...)`，锁屏页可即时显示错误。
- **发布产物**：`dist/OfflineVault-v1.2-release.apk` 重新打包完成（约 53.5 MB）。
- **阻塞**：用户提供图标文件在当前环境未找到物理路径，待用户重新上传/提供文件路径后可完成 launcher icon 替换。

## Session compaction (2026-04-20 SQLCipher fix)
- **崩溃**：`SupportFactory(passphrase)` 默认首次打开后**清零**传入的 `byte[]`，与 `AppViewModel.cachedPassphrase` 为同一引用，导致 Room Flow 再次访问 DB 时密钥已全 0 → `passphrase cleared` / `file is not a database`。
- **修复**：`AppDatabase` 使用 `SupportFactory(passphrase, null, false)` 禁止自动清零。
- **版本**：`versionCode=4` / `versionName=1.3`；产物 `dist/OfflineVault-v1.3-release.apk`（并覆盖同名 `OfflineVault-v1.2-release.apk` 为当前构建）。

## Session compaction (2026-04-16 icon update)
- 已使用 `C:\Users\WenboYang\Downloads\密码锁图标.png` 替换启动图标源，拷贝到 `res/drawable-nodpi/ic_launcher_source.png`。
- `ic_launcher_foreground.xml` 改为位图前景（含 10dp inset），`ic_launcher_background.xml` 改为浅色纯底，适配 adaptive icon。
- 先前已完成：锁屏态错误提示内联显示、指纹错误回传、首次冷启动可直接指纹解锁（通过加密持久化 db passphrase）。
- 新包已生成：`dist/OfflineVault-v1.2-release.apk`（约 55.6 MB）。

## Session (2026-12-03 界面重设计 v1.4)
- **方向**：老式保险柜。石墨灰中性底色 + 唯一的黄铜强调色（深色 `#C9A45C` / 浅色 `#8A6A2E`），跟随系统深浅色。
- **主题**：`Theme.kt` 重写，去掉靛蓝/青绿/橙三色和动态取色；新增 `LocalVaultPalette`（muted、hairline、拨盘色）、`VaultEasing`、`vaultFieldColors()`；字重只用 400/500；圆角 6/8/10/14/20。
- **锁定页/设置主密码页**：去掉三个彩色圆斑和渐变，换成代码绘制的保险柜拨盘 `ui/components/VaultDial.kt`（0–99 刻度，进入时转回零位，点解锁会转动，出错时回弹）。设置主密码页现在会显示错误提示。
- **列表/编辑/设置**：统一 `ScreenHeader`；卡片去掉顶部渐变色带，标记色只用在首字方块；编辑页改为分区排版；标记颜色改为 8 个预设色 + 可展开的自定义；设置页改为分组列表。
- **图标**：矢量保险柜拨盘（自适应图标 + Android 13 单色层），删除 2.2 MB 的 AI 生成位图（移到 `_backup_v1.3/`）。
- **版本**：`versionCode=5` / `versionName=1.4`；新增 `scripts/build-release.ps1` 打包到 `dist/`。
- 旧版源码和资源备份在 `_backup_v1.3/`。

## Session (2026-12-03 导出修复 v1.4.1)
- 打包失败根因：`C:\Pacvue\Java\JDK17`（Zulu 17.0.19）缺 `lib\jrt-fs.jar`，Gradle 编译 .kts 时报 "Cannot access 'java.lang.Object'"。已重装；`build-release.ps1` 会检查 JDK 完整性并强制 `-Dorg.gradle.java.home`。
- 导出/恢复：改到 `Dispatchers.IO` 执行（每条记录 2 次 PBKDF2，之前在主线程）；错误提示带异常类型（`describeError`），并 `Log.e("OfflineVault", …)`。
- 指纹解锁后没有缓存主密码，之前无法导出；现在导出/恢复前弹 `BackupPasswordDialog` 让用户输入一次主密码。
- 备份文件名改为 `OfflineVault-backup-yyyyMMdd-HHmm.json`。

## Session (2026-12-03 修改主密码 v1.5)
- 设置 → 安全 → 修改主密码（`ChangePasswordDialog`）。
- 实现：数据库密钥保持不变，不做 SQLCipher rekey。改密码后，用新主密码经 PBKDF2（独立盐）派生的 AES-GCM 密钥加密原数据库密钥，存在 `db_passphrase_wrapped` / `db_wrap_salt`。
- 解锁统一走 `MasterKeyManager.resolveDatabasePassphrase()`：有包装密钥就解包，否则按旧方式由「主密码 + 种子」推算。没改过密码的用户行为不变。
- 指纹解锁使用的持久化数据库密钥不变，所以不受影响。修改前导出的备份仍需用旧密码恢复。
- 空密码点解锁闪退（BouncyCastle PBKDF2 "password empty"）：`verifyMasterPassword` 与 `unlockWithPassword` 都拦截空密码。
- 忘记主密码：锁定页「忘记主密码？」和修改主密码弹窗里的「忘记原密码？用指纹验证」。通过 BiometricPrompt（指纹/面容/手机锁屏凭据）验证后，用指纹解锁时持久化的数据库密钥 + 新密码调用 `MasterKeyManager.resetMasterPassword()`。验证 2 分钟内有效。没有指纹解锁记录时无法重设。
