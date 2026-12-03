param(
    [switch]$BuildOnly,
    [string]$GradleVersion = "8.7"
)

$ErrorActionPreference = "Stop"

function Resolve-AdbPath {
    $fromPath = Get-Command adb -ErrorAction SilentlyContinue
    if ($null -ne $fromPath) {
        return $fromPath.Source
    }

    $candidates = @(
        (Join-Path $env:LOCALAPPDATA "Android\Sdk\platform-tools\adb.exe"),
        (Join-Path $env:USERPROFILE "AppData\Local\Android\Sdk\platform-tools\adb.exe")
    )

    foreach ($candidate in $candidates) {
        if (Test-Path $candidate) {
            return $candidate
        }
    }

    return $null
}

function Resolve-SdkPath {
    $candidates = @()
    if (![string]::IsNullOrWhiteSpace($env:ANDROID_HOME)) { $candidates += $env:ANDROID_HOME }
    if (![string]::IsNullOrWhiteSpace($env:ANDROID_SDK_ROOT)) { $candidates += $env:ANDROID_SDK_ROOT }
    $candidates += @(
        (Join-Path $env:LOCALAPPDATA "Android\Sdk"),
        (Join-Path $env:USERPROFILE "AppData\Local\Android\Sdk"),
        "C:\Android\Sdk"
    )
    foreach ($candidate in $candidates) {
        if (![string]::IsNullOrWhiteSpace($candidate) -and (Test-Path $candidate)) {
            return $candidate
        }
    }
    return $null
}

$projectRoot = (Resolve-Path (Join-Path $PSScriptRoot "..")).Path
Set-Location $projectRoot

if (!(Test-Path ".\gradlew.bat")) {
    Write-Host "gradlew not found. Bootstrapping wrapper..."
    & (Join-Path $PSScriptRoot "bootstrap-gradle-wrapper.ps1") -GradleVersion $GradleVersion
}

$sdkPath = Resolve-SdkPath
if ($null -eq $sdkPath) {
    throw "Android SDK not found. Install Android Studio SDK first, then re-run."
}

$localProperties = Join-Path $projectRoot "local.properties"
if (!(Test-Path $localProperties)) {
    "sdk.dir=$($sdkPath -replace '\\','\\')" | Out-File -FilePath $localProperties -Encoding ASCII
    Write-Host "Created local.properties with sdk.dir=$sdkPath"
}

Write-Host "Building debug APK..."
& ".\gradlew.bat" checkOfflineConstraints :app:assembleDebug

$apkPath = Join-Path $projectRoot "app\build\outputs\apk\debug\app-debug.apk"
if (!(Test-Path $apkPath)) {
    throw "APK not found: $apkPath"
}

Write-Host "APK built successfully: $apkPath"

if ($BuildOnly) {
    exit 0
}

$adbPath = Resolve-AdbPath
if ($null -eq $adbPath) {
    Write-Host "adb not found. Please install Android platform-tools or Android Studio first."
    Write-Host "APK is ready at: $apkPath"
    exit 1
}

Write-Host "Using adb: $adbPath"
& $adbPath start-server
& $adbPath devices
& $adbPath install -r $apkPath

Write-Host "Install command executed. Check your phone for install prompt."
