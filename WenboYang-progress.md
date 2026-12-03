# Offline Password Manager Progress

## Implemented
- Bootstrapped Android project with Kotlin + Compose + Material3; encrypted Room + SQLCipher; offline-only.
- **v1.1 UX/data:** Per-item custom columns (`ItemFieldDef` + `CustomFieldValue`), no global fields tab; JSON **schema v2** export; import supports **v1 + v2**; `VaultItem.accentColorArgb` for card accent strip; vault search (title/account); delete confirm dialog; password fields masked + visibility toggle; `BackHandler` + `enableOnBackInvokedCallback` for editor back; biometric button no longer shows repeated first-use dialog; adaptive launcher icon + label `离线保险库`.
- Import confirmation + pre-import auto-backup under `files/auto_backups/`.
- Tests: `ConvertersTest`, instrumented no-INTERNET check.

## Remaining Verification Limits
- Device install requires a connected phone: `adb devices` must show a device (USB + USB debugging + authorize PC).

## Build/Install Automation Updates
- Added `scripts/bootstrap-gradle-wrapper.ps1` to auto-generate `gradlew` without preinstalled Gradle.
- Added `scripts/install-debug.ps1` for one-command build/install.
- Added SDK auto-detection and `local.properties` generation in install script.
- Command-line SDK installed at `C:\Android\Sdk` (platform-tools, platform android-35, build-tools 34/35).
- Debug APK builds successfully: `app\build\outputs\apk\debug\app-debug.apk`.
- Build fixes applied: `com.google.android.material:material` for XML theme; `kotlinx-serialization-json` 1.6.3 for Kotlin 1.9; `MainActivity` extends `FragmentActivity` for `BiometricPrompt`; `@OptIn(ExperimentalMaterial3Api)` on screens using `TopAppBar`.
