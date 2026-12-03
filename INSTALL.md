# Install Guide (Windows)

## One-command build and install

Run in PowerShell at project root:

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\install-debug.ps1
```

What it does:
- Auto-creates `gradlew` if missing.
- Runs offline constraints check.
- Builds debug APK.
- Uses `adb` to install to your connected Android device.

## Build APK only

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\install-debug.ps1 -BuildOnly
```

APK output:
- `app\build\outputs\apk\debug\app-debug.apk`

## Phone prerequisites
- Enable Developer options and USB debugging.
- Allow app install prompts on the device.
- Connect device with USB and authorize the computer.

## If SDK was installed via command line (this machine)

- SDK root: `C:\Android\Sdk`
- `adb`: `C:\Android\Sdk\platform-tools\adb.exe`

Check that the phone appears:

```powershell
& "C:\Android\Sdk\platform-tools\adb.exe" devices
```

Install the already-built APK without rebuilding:

```powershell
& "C:\Android\Sdk\platform-tools\adb.exe" install -r ".\app\build\outputs\apk\debug\app-debug.apk"
```

## No USB cable

Copy `app\build\outputs\apk\debug\app-debug.apk` to the phone (e.g. cloud drive, messenger file transfer), then open the file on the phone and install (allow install from that source in system settings).
