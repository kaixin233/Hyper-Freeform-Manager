# Hyper Freeform Manager 诊断采集（Windows PowerShell）
# 用法: 在本目录执行  powershell -ExecutionPolicy Bypass -File .\collect-diag.ps1
$out = "hf-diag-" + (Get-Date -Format "yyyyMMdd-HHmmss")
New-Item -ItemType Directory -Path $out | Out-Null
Write-Host "输出目录: $out"

Write-Host "[1/4] 设备信息"
@(
  (adb shell getprop ro.product.model),
  (adb shell getprop ro.mi.os.version.code),
  (adb shell getprop ro.build.version.release),
  (adb shell getprop ro.build.version.sdk),
  (adb shell getprop ro.build.display.id),
  (adb shell pm path com.miui.home),
  (adb shell pm path com.android.systemui)
) | Out-File -Encoding utf8 "$out\props.txt"

Write-Host "[2/4] 模块日志"
adb logcat -d -s HyperFreeform | Out-File -Encoding utf8 "$out\logcat-hf.txt"
adb logcat -d -s SystemUI:E AndroidRuntime:E | Out-File -Encoding utf8 "$out\logcat-crash.txt"

Write-Host "[3/4] 小米桌面 APK"
$apk = ((adb shell pm path com.miui.home) -replace "package:", "" | Select-Object -First 1)
if ($apk) { adb pull $apk "$out\miui-home.apk" }

Write-Host "[4/4] SystemUI APK"
adb pull /system/product/priv-app/SystemUI/SystemUI.apk "$out\SystemUI.apk"

Write-Host ""
Write-Host "完成。请把整个目录 $out 打包发回。"
Get-ChildItem $out
