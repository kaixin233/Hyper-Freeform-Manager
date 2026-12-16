#!/usr/bin/env bash
# Hyper Freeform Manager 诊断采集（macOS / Linux）
# 用法: bash collect-diag.sh
set -u
OUT="hf-diag-$(date +%Y%m%d-%H%M%S)"
mkdir -p "$OUT"
echo "输出目录: $OUT"

echo "[1/4] 设备信息"
{
  adb shell getprop ro.product.model
  adb shell getprop ro.mi.os.version.code
  adb shell getprop ro.build.version.release
  adb shell getprop ro.build.version.sdk
  adb shell getprop ro.build.display.id
  adb shell pm path com.miui.home
  adb shell pm path com.android.systemui
} > "$OUT/props.txt" 2>&1

echo "[2/4] 模块日志"
adb logcat -d -s HyperFreeform > "$OUT/logcat-hf.txt" 2>&1
adb logcat -d -s SystemUI:E AndroidRuntime:E > "$OUT/logcat-crash.txt" 2>&1

echo "[3/4] 小米桌面 APK"
APK=$(adb shell pm path com.miui.home | head -1 | tr -d '\r' | sed 's/package://')
if [ -n "$APK" ]; then
  adb pull "$APK" "$OUT/miui-home.apk" || true
fi

echo "[4/4] SystemUI APK"
adb pull /system/product/priv-app/SystemUI/SystemUI.apk "$OUT/SystemUI.apk" 2>/dev/null || true

echo
echo "完成。请把整个目录 $OUT 打包发回。"
ls -la "$OUT"
