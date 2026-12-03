# 离线保险库 OfflineVault

一个完全离线的 Android 密码本。所有数据只保存在这台手机上，应用不申请网络权限，也不依赖任何云服务。

当前版本：**1.5**（versionCode 7）　·　最低支持 Android 9（API 28）　·　目标 Android 15（API 35）

---

## 功能

**密码库**
- 保存标题、账号、密码、备注，按标题或账号搜索
- 每条记录可以加自定义字段（字段名、内容、是否必填），只对这一条生效
- 每条记录可以选一个标记颜色（8 个预设色或自定义），显示在列表的首字方块上
- 密码默认隐藏，点眼睛图标显示

**解锁**
- 主密码解锁；也可以用指纹、面容或手机锁屏密码解锁
- 应用在后台超过 3 分钟，回到前台时自动锁定；设置里可以立即锁定

**主密码**
- 设置 → 修改主密码：输入原密码和新密码
- 忘记主密码：在锁定页点「忘记主密码？」，或在修改弹窗里点「忘记原密码？用指纹验证」。通过指纹 / 锁屏凭据验证后，可以直接设置新密码（详见[安全设计](#安全设计)）

**备份与恢复**
- 导出为 JSON 文件，账号和密码字段用主密码加密
- 从备份恢复会**覆盖**当前数据；恢复前会自动把当前数据另存一份到应用私有目录
- 兼容旧版 v1 格式的备份

**界面**
- 跟随系统深色 / 浅色模式
- 石墨灰配黄铜色的配色；锁定页是一个可转动的保险柜拨盘
- 自适应图标，支持 Android 13 及以上的主题图标

---

## 安全设计

| 项目 | 做法 |
|---|---|
| 网络 | Manifest 不申请 `INTERNET` 权限。构建任务 `checkOfflineConstraints` 发现网络权限或 okhttp / retrofit / ktor / volley 依赖会直接让构建失败；仪器测试也会检查一遍 |
| 数据库 | Room + SQLCipher 4.5，整个数据库文件加密 |
| 主密码 | 只保存 PBKDF2-HMAC-SHA256（120,000 次迭代，16 字节随机盐）的哈希，不保存明文 |
| 数据库密钥 | 首次设置时由「主密码 + 32 字节随机种子」经 SHA-256 推算。修改或重设过主密码后，数据库密钥本身保持不变，改为用新主密码派生的 AES-256-GCM 密钥加密保存（不需要重新加密整个数据库） |
| 敏感配置 | 哈希、盐、种子、加密后的数据库密钥都存放在 `EncryptedSharedPreferences` 中，由 Android Keystore 保护 |
| 指纹解锁 | 解锁成功后，数据库密钥会存入上面的加密配置，指纹 / 锁屏凭据验证通过后直接读取。所以指纹解锁不需要主密码，「忘记主密码」也依赖这一点 |
| 备份文件 | 每个账号、密码值单独用 AES-256-GCM 加密，密钥由主密码经 PBKDF2（120,000 次，每个值独立的盐）派生 |
| 系统备份 | `android:allowBackup="false"`，数据不会进入 Google / 厂商云备份 |

**使用前请了解：**

- **备份文件里只有账号和密码是加密的**，标题、备注、自定义字段是明文。请把备份文件当作敏感文件保管。
- 备份用的是**导出当时的主密码**。改过主密码后，旧备份仍要用旧密码恢复，建议改完马上重新导出一份。
- 系统身份验证允许使用**手机锁屏密码**，所以知道你手机锁屏密码的人可以解锁，也可以重设主密码。
- 如果手机上没有可用的指纹 / 锁屏凭据，又忘记了主密码，数据**无法找回**。
- 卸载应用或清除应用数据会删除全部记录，请先导出备份。

---

## 构建

### 环境要求

- **JDK 17 – 21，并且必须是完整的 JDK**：`lib\jrt-fs.jar` 和 `lib\modules` 都要在。缺 `jrt-fs.jar` 时，Gradle 编译 `.kts` 脚本会报一大串 `Cannot access 'java.lang.Object'`。Gradle 8.7 不支持 JDK 22 及以上。
- **Android SDK**：platform `android-35`，build-tools 34 / 35。本机默认路径是 `C:\Android\Sdk`，写在 `local.properties` 的 `sdk.dir` 里（该文件不提交，每台电脑自己生成）。
- Gradle 8.7 由 `gradlew` 自动下载。工具链版本：AGP 8.5.2、Kotlin 1.9.24、Compose BOM 2024.09。

### 打包 release APK

在项目根目录的 PowerShell 里运行：

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\build-release.ps1
```

脚本会：
1. 检查当前 JDK 是否可用。不可用时，自动在 `C:\Pacvue\Java`、Android Studio 自带的 `jbr`、`C:\Program Files\Java` 等位置找一个完整的 JDK 17 – 21
2. 执行 `checkOfflineConstraints` 和 `:app:assembleRelease`
3. 把产物复制为 `dist\OfflineVault-v<版本号>-release.apk`

加 `-Install` 会在打包后通过 adb 装到 USB 连接的手机上。

> release 包目前使用 **debug 签名**，方便直接安装。如果要上架或分发给别人，需要先在 `app/build.gradle.kts` 里配置正式的 `signingConfigs`，并把 keystore 放在仓库之外（`.gitignore` 已经忽略 `*.jks` / `*.keystore`）。

### 调试包

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\install-debug.ps1           # 构建并安装
powershell -ExecutionPolicy Bypass -File .\scripts\install-debug.ps1 -BuildOnly # 只构建
```

手机端准备（打开 USB 调试、没有数据线时怎么装）见 [INSTALL.md](INSTALL.md)。

### 测试

```powershell
.\gradlew.bat :app:testDebugUnitTest          # 单元测试
.\gradlew.bat :app:connectedDebugAndroidTest  # 仪器测试（需要连接手机）
```

---

## 项目结构

```
app/src/main/java/com/example/passwordmanager/
├── MainActivity.kt              入口：锁定状态切换、底部导航、导入导出和改密码的弹窗
├── VaultApp.kt                  捕获未处理的崩溃，写入日志
├── CrashReportActivity.kt       下次启动时展示崩溃日志（只用系统原生控件）
├── data/
│   ├── VaultRepository.kt       增删改查、导出、导入
│   ├── db/                      Room 数据库、DAO、v1→v2 迁移
│   └── model/                   VaultItem、ItemFieldDef、CustomFieldValue
├── export/
│   ├── JsonExportService.kt     备份文件读写（schema v1 / v2）
│   └── ExportCrypto.kt          备份字段的 AES-GCM 加解密
├── security/
│   ├── MasterKeyManager.kt      主密码哈希、数据库密钥推算 / 包装、修改 / 重设主密码
│   └── BiometricUnlockManager.kt  系统身份验证（指纹 / 面容 / 锁屏凭据）
└── ui/
    ├── AppViewModel.kt          锁定状态、解锁、保存、导入导出、改密码
    ├── auth/                    锁定页、设置主密码页
    ├── screens/                 密码库列表、编辑页、设置页
    ├── components/              拨盘、标题栏、标记色选择、各种弹窗
    └── theme/                   配色、字体、圆角

app/src/main/res/
├── drawable/                    矢量图标（拨盘前景、单色层、背景）
├── mipmap-anydpi-v26/           自适应图标
└── values/, values-night/       窗口底色、系统栏颜色

scripts/
├── build-release.ps1            打包 release APK（含 JDK 自动选择）
├── install-debug.ps1            构建并安装 debug 包
└── bootstrap-gradle-wrapper.ps1 缺少 gradlew 时生成
```

---

## 备份文件格式（schema v2）

```json
{
  "schemaVersion": 2,
  "exportedAt": 1764750000000,
  "encrypted": "true",
  "items": [
    {
      "title": "示例邮箱",
      "account": "<base64(salt16 + iv12 + 密文 + tag)>",
      "password": "<base64(salt16 + iv12 + 密文 + tag)>",
      "note": "",
      "createdAt": 1764750000000,
      "updatedAt": 1764750000000,
      "accentColorArgb": -3562404,
      "fieldDefinitions": [
        { "id": 1, "name": "安全问题", "type": "TEXT", "required": false, "sortOrder": 0 }
      ],
      "customFields": { "1": "答案" }
    }
  ]
}
```

- `encrypted` 为 `"true"` 时，`account` 和 `password` 是密文，恢复时用当前主密码解密。
- `customFields` 的键是 `fieldDefinitions[].id`，恢复时会重新分配 ID。
- v1 格式（全局自定义字段、无加密）仍然可以导入。

---

## 版本记录

| 版本 | 内容 |
|---|---|
| 1.5 | 修改主密码；用指纹验证重设主密码；修复空密码点「解锁」时闪退 |
| 1.4.1 | 导出 / 恢复改到后台线程执行；指纹解锁后导出前先输入主密码；错误提示带异常类型 |
| 1.4 | 界面重新设计（石墨 + 黄铜、保险柜拨盘锁定页）；新矢量图标；标记色改为预设色 |
| 1.3 | 修复 SQLCipher 清零密钥导致的「file is not a database」 |
| 1.2 | 指纹冷启动解锁；锁定页内联错误提示；新图标 |
| 1.1 | 每条记录的自定义字段；JSON schema v2；标记颜色；搜索 |

更详细的开发记录见 `yangwenbo-progress.md`。
