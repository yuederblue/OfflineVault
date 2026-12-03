# 打包 release APK 并复制到 dist\ 目录
# 用法（在项目根目录的 PowerShell 里运行）：
#   powershell -ExecutionPolicy Bypass -File .\scripts\build-release.ps1
# 加 -Install 会在打包后用 adb 装到已连接的手机上

param(
    [switch]$Install
)

$ErrorActionPreference = "Stop"

$projectRoot = (Resolve-Path (Join-Path $PSScriptRoot "..")).Path
Set-Location $projectRoot

# 从 app\build.gradle.kts 读出版本号，用来命名 APK
$gradleText = Get-Content ".\app\build.gradle.kts" -Raw
$versionName = "dev"
if ($gradleText -match 'versionName\s*=\s*"([^"]+)"') { $versionName = $Matches[1] }

# ---- 选一个 Gradle 8.7 能用的 JDK（17 到 21）----
# Gradle 8.7 跑在 JDK 22 及以上会报 "Cannot access 'java.lang.Object'"
function Get-JdkMajor([string]$jdkHome) {
    if ([string]::IsNullOrWhiteSpace($jdkHome)) { return $null }
    $release = Join-Path $jdkHome "release"
    if (!(Test-Path $release)) { return $null }
    $line = Select-String -Path $release -Pattern '^JAVA_VERSION="([0-9]+)' | Select-Object -First 1
    if ($null -eq $line) { return $null }
    return [int]$line.Matches[0].Groups[1].Value
}

# Gradle 编译 .kts 脚本要靠 lib\jrt-fs.jar 读取 JDK 类，缺了会报 "Cannot access 'java.lang.Object'"
function Test-JdkOk([string]$jdkHome) {
    $major = Get-JdkMajor $jdkHome
    return ($null -ne $major -and $major -ge 17 -and $major -le 21 -and
            (Test-Path (Join-Path $jdkHome "bin\java.exe")) -and
            (Test-Path (Join-Path $jdkHome "bin\javac.exe")) -and
            (Test-Path (Join-Path $jdkHome "lib\modules")) -and
            (Test-Path (Join-Path $jdkHome "lib\jrt-fs.jar")))
}

$currentJdk = $env:JAVA_HOME
if ([string]::IsNullOrWhiteSpace($currentJdk)) {
    $javaCmd = Get-Command java -ErrorAction SilentlyContinue
    if ($null -ne $javaCmd) { $currentJdk = Split-Path (Split-Path $javaCmd.Source -Parent) -Parent }
}

if (Test-JdkOk $currentJdk) {
    $chosenJdk = $currentJdk
} else {
    $currentMajor = Get-JdkMajor $currentJdk
    Write-Host "Current JDK ($currentJdk, version $currentMajor) can't be used (needs a complete JDK 17-21). Looking for another ..."
    $roots = @(
        "C:\Pacvue\Java",
        "C:\Program Files\Android\Android Studio\jbr",
        "C:\Program Files\Android\Android Studio\jre",
        (Join-Path $env:LOCALAPPDATA "Programs\Android Studio\jbr"),
        "C:\Program Files\Java",
        "C:\Program Files\Eclipse Adoptium",
        "C:\Program Files\Microsoft",
        "C:\Program Files\Zulu",
        "C:\Program Files\Amazon Corretto",
        "C:\Program Files\BellSoft",
        (Join-Path $env:USERPROFILE ".jdks")
    )
    $candidates = @()
    foreach ($root in $roots) {
        if (!(Test-Path $root)) { continue }
        if (Test-JdkOk $root) { $candidates += $root }
        Get-ChildItem $root -Directory -ErrorAction SilentlyContinue | ForEach-Object {
            if (Test-JdkOk $_.FullName) { $candidates += $_.FullName }
        }
    }
    # 优先用 17（和项目的 jvmTarget 一致），其次 21
    # 先按版本（17 优先），同版本里优先 Android Studio / JetBrains 的 jbr
    $chosenJdk = $candidates | Sort-Object @{ Expression = { Get-JdkMajor $_ } }, @{ Expression = { if ($_ -match 'jbr') { 0 } else { 1 } } } | Select-Object -First 1
    if ($null -eq $chosenJdk) {
        throw ("No JDK 17-21 found. Install one, e.g.:  winget install Microsoft.OpenJDK.17`n" +
               "or set JAVA_HOME to Android Studio's bundled JDK (Android Studio\jbr), then re-run.")
    }
}

$env:JAVA_HOME = $chosenJdk
$env:Path = (Join-Path $chosenJdk "bin") + ";" + $env:Path
Write-Host "Using JDK $(Get-JdkMajor $chosenJdk): $chosenJdk"

# 用户目录下的 gradle.properties 里如果写了 org.gradle.java.home，会盖过 JAVA_HOME
$userGradleProps = Join-Path $(if ($env:GRADLE_USER_HOME) { $env:GRADLE_USER_HOME } else { Join-Path $env:USERPROFILE ".gradle" }) "gradle.properties"
if (Test-Path $userGradleProps) {
    $override = Select-String -Path $userGradleProps -Pattern '^\s*org\.gradle\.java\.home' | Select-Object -First 1
    if ($null -ne $override) {
        Write-Host "Note: $userGradleProps sets $($override.Line.Trim()) - overriding it for this build."
    }
}

# 停掉之前用错误 JDK 启动的 Gradle 守护进程
& ".\gradlew.bat" --stop | Out-Null

Write-Host "Building release APK v$versionName ..."
& ".\gradlew.bat" "-Dorg.gradle.java.home=$chosenJdk" checkOfflineConstraints :app:assembleRelease
if ($LASTEXITCODE -ne 0) {
    throw "Gradle build failed (exit $LASTEXITCODE). Copy the error output above and send it back."
}

$apkPath = Join-Path $projectRoot "app\build\outputs\apk\release\app-release.apk"
if (!(Test-Path $apkPath)) {
    throw "APK not found: $apkPath"
}

$distDir = Join-Path $projectRoot "dist"
New-Item -ItemType Directory -Force -Path $distDir | Out-Null
$target = Join-Path $distDir "OfflineVault-v$versionName-release.apk"
Copy-Item $apkPath $target -Force

$sizeMb = [math]::Round((Get-Item $target).Length / 1MB, 1)
Write-Host ""
Write-Host "Done: $target ($sizeMb MB)"

if ($Install) {
    $adb = "C:\Android\Sdk\platform-tools\adb.exe"
    $fromPath = Get-Command adb -ErrorAction SilentlyContinue
    if ($null -ne $fromPath) { $adb = $fromPath.Source }
    if (!(Test-Path $adb)) { throw "adb not found. Install Android platform-tools first." }
    & $adb install -r $target
}
