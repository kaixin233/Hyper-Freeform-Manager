#!/usr/bin/env bash
# Hyper Freeform Manager - diagnostics collector (macOS / Linux)
# Usage: bash collect-diag.sh
set -u

OUT="hf-diag-$(date +%Y%m%d-%H%M%S)"
mkdir -p "$OUT"
echo "output   : $OUT"

echo "[1/5] device properties"
{
  echo "model=$(adb shell getprop ro.product.model | tr -d '\r')"
  echo "mi_os_version_name=$(adb shell getprop ro.mi.os.version.name | tr -d '\r')"
  echo "mi_os_version_code=$(adb shell getprop ro.mi.os.version.code | tr -d '\r')"
  echo "android_release=$(adb shell getprop ro.build.version.release | tr -d '\r')"
  echo "sdk=$(adb shell getprop ro.build.version.sdk | tr -d '\r')"
  echo "display_id=$(adb shell getprop ro.build.display.id | tr -d '\r')"
  echo "home_apk=$(adb shell pm path com.miui.home | tr -d '\r' | tr '\n' ' ')"
  echo "systemui_apk=$(adb shell pm path com.android.systemui | tr -d '\r' | tr '\n' ' ')"
} > "$OUT/props.txt" 2>&1

echo "[2/5] module log (the key file)"
adb logcat -d -s HyperFreeform > "$OUT/logcat-hf.txt" 2>&1

echo "[3/5] crash log"
adb logcat -d -s SystemUI:E AndroidRuntime:E > "$OUT/logcat-crash.txt" 2>&1

echo "[4/5] LSPosed module state"
{
  echo "--- lsposed status ---"
  adb shell su -c "/data/adb/modules/zygisk_lsposed/lspctl status" 2>&1
  echo "--- module processes ---"
  adb shell ps -A -o PID,NAME 2>&1 | grep -E "system_server|com.miui.home|systemui"
} > "$OUT/lsposed.txt" 2>&1

echo "[5/5] APKs (optional, for offline hook analysis)"
HOME_APK=$(adb shell pm path com.miui.home | head -1 | tr -d '\r' | sed 's/package://')
[ -n "$HOME_APK" ] && adb pull "$HOME_APK" "$OUT/miui-home.apk" >/dev/null 2>&1
SYSUI_APK=$(adb shell pm path com.android.systemui | head -1 | tr -d '\r' | sed 's/package://')
[ -n "$SYSUI_APK" ] && adb pull "$SYSUI_APK" "$OUT/systemui.apk" >/dev/null 2>&1
adb shell su -c "cp /system_ext/framework/Miui-WindowManager-Shell.jar /data/local/tmp/mwshell.jar" >/dev/null 2>&1
adb pull /data/local/tmp/mwshell.jar "$OUT/miui-windowmanager-shell.jar" >/dev/null 2>&1

echo
echo "done. Please send back the whole folder: $OUT"
ls -la "$OUT"
