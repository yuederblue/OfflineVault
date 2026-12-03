param(
    [string]$GradleVersion = "8.7"
)

$ErrorActionPreference = "Stop"

$projectRoot = (Resolve-Path (Join-Path $PSScriptRoot "..")).Path
Set-Location $projectRoot

if (Test-Path (Join-Path $projectRoot "gradlew.bat")) {
    Write-Host "gradlew already exists."
    exit 0
}

$toolsDir = Join-Path $projectRoot ".tools"
$zipPath = Join-Path $toolsDir "gradle-$GradleVersion-bin.zip"
$extractRoot = Join-Path $toolsDir "gradle-$GradleVersion"
$extractDir = Join-Path $extractRoot "gradle-$GradleVersion"
$distributionUrl = "https://services.gradle.org/distributions/gradle-$GradleVersion-bin.zip"

New-Item -ItemType Directory -Path $toolsDir -Force | Out-Null

if (!(Test-Path $zipPath)) {
    Write-Host "Downloading Gradle $GradleVersion..."
    Invoke-WebRequest -Uri $distributionUrl -OutFile $zipPath
}

if (!(Test-Path $extractDir)) {
    if (Test-Path $extractRoot) {
        Remove-Item -Recurse -Force $extractRoot
    }
    New-Item -ItemType Directory -Path $extractRoot -Force | Out-Null
    Write-Host "Extracting Gradle package..."
    Expand-Archive -Path $zipPath -DestinationPath $extractRoot -Force
}

$gradleBat = Join-Path $extractDir "bin\gradle.bat"
if (!(Test-Path $gradleBat)) {
    throw "Cannot find $gradleBat"
}

Write-Host "Generating Gradle wrapper..."
& $gradleBat wrapper --gradle-version $GradleVersion

if (!(Test-Path (Join-Path $projectRoot "gradlew.bat"))) {
    throw "gradle wrapper generation failed."
}

Write-Host "Gradle wrapper is ready."
