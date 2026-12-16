# Hyper Freeform Manager - diagnostics collector (Windows PowerShell)
# Usage: powershell -ExecutionPolicy Bypass -File .\collect-diag.ps1
#
# NOTE: keep this file UTF-8 *with BOM*. PowerShell 5.1 reads BOM-less UTF-8 as
# the system ANSI code page, which corrupts non-ASCII literals and breaks parsing.

$ErrorActionPreference = 'Continue'

function Resolve-Adb {
    $cmd = Get-Command adb -ErrorAction SilentlyContinue
    if ($cmd) { return $cmd.Source }
    $candidates = @(
        "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe",
        "$env:USERPROFILE\AppData\Local\Android\Sdk\platform-tools\adb.exe",
        "$env:ANDROID_HOME\platform-tools\adb.exe",
        "$env:ANDROID_SDK_ROOT\platform-tools\adb.exe",
        "C:\Android\platform-tools\adb.exe"
    )
    foreach ($c in $candidates) {
        if ($c -and (Test-Path $c)) { return $c }
    }
    return $null
}

$adb = Resolve-Adb
if (-not $adb) {
    Write-Error "adb not found. Install Android platform-tools or add it to PATH."
    exit 1
}

$out = "hf-diag-" + (Get-Date -Format "yyyyMMdd-HHmmss")
New-Item -ItemType Directory -Path $out | Out-Null
Write-Host "adb      : $adb"
Write-Host "output   : $out"

Write-Host "[1/5] device properties"
@(
  "model=" + (& $adb shell getprop ro.product.model)
  "mi_os_version_name=" + (& $adb shell getprop ro.mi.os.version.name)
  "mi_os_version_code=" + (& $adb shell getprop ro.mi.os.version.code)
  "android_release=" + (& $adb shell getprop ro.build.version.release)
  "sdk=" + (& $adb shell getprop ro.build.version.sdk)
  "display_id=" + (& $adb shell getprop ro.build.display.id)
  "home_apk=" + ((& $adb shell pm path com.miui.home) -join ' ')
  "systemui_apk=" + ((& $adb shell pm path com.android.systemui) -join ' ')
) | Out-File -Encoding utf8 "$out\props.txt"

Write-Host "[2/5] module log (the key file)"
& $adb logcat -d -s HyperFreeform 2>&1 | Out-File -Encoding utf8 "$out\logcat-hf.txt"

Write-Host "[3/5] crash log"
& $adb logcat -d -s SystemUI:E AndroidRuntime:E 2>&1 | Out-File -Encoding utf8 "$out\logcat-crash.txt"

Write-Host "[4/5] LSPosed module state"
$lsp = @()
$lsp += "--- lsposed status ---"
$lsp += (& $adb shell su -c "/data/adb/modules/zygisk_lsposed/lspctl status" 2>&1)
$lsp += "--- module processes ---"
$lsp += (& $adb shell ps -A -o PID,NAME 2>&1 | Select-String "system_server|com.miui.home|systemui")
$lsp | Out-File -Encoding utf8 "$out\lsposed.txt"

Write-Host "[5/5] APKs (optional, for offline hook analysis)"
$homeApk = ((& $adb shell pm path com.miui.home) -join "").Trim().Replace("package:", "")
if ($homeApk) { & $adb pull $homeApk "$out\miui-home.apk" 2>&1 | Out-Null }
$sysUiApk = ((& $adb shell pm path com.android.systemui) -join "").Trim().Replace("package:", "")
if ($sysUiApk) { & $adb pull $sysUiApk "$out\systemui.apk" 2>&1 | Out-Null }
$shellJar = (& $adb shell ls /system_ext/framework/Miui-WindowManager-Shell.jar 2>&1)
if ($shellJar) {
    & $adb shell su -c "cp /system_ext/framework/Miui-WindowManager-Shell.jar /data/local/tmp/mwshell.jar" 2>&1 | Out-Null
    & $adb pull /data/local/tmp/mwshell.jar "$out\miui-windowmanager-shell.jar" 2>&1 | Out-Null
}

Write-Host ""
Write-Host "done. Please send back the whole folder: $out"
Get-ChildItem $out | Select-Object Name, Length | Format-Table -AutoSize
