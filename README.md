# Hyper Freeform Manager · Hyper 小窗管理器

面向 **小米 HyperOS 4 / Android 17** 的 LSPosed 模块：**让已经贴边的小窗持续以前台方式运行**，
避免应用被系统冻结、画面停止刷新。

当前版本：**v1.7.0**

> v1.7.0 起，模块只保留这一项功能；此前版本里的「应用内上滑进入小窗 / 任务中心卡片以小窗打开」
> 等进入小窗相关代码已全部移除。

---

## 功能：贴边小窗保持前台运行

MIUI / HyperOS 的自由窗口贴到屏幕边缘后，系统会把它转入后台，进程随后可能被冻结，
于是视频、动画、渲染全部停住。系统在做这个判定前会问一次系统服务：**这个贴边窗口是否需要保持前台**。

在 HyperOS 4（Android 17）上，该判定位于：

    com.android.server.wm.MiuiFreeFormManagerServiceStub
        boolean getMiuiFreeformIsForegroundPin(int taskId)     // 判定
        void     setMiuiFreeformIsForegroundPin(int taskId, boolean)
    com.android.server.wm.Task
        void setMiuiFreeformIsForegroundPin(boolean)            // Task 上的标记位

> 旧版本 HyperOS / MIUI 的判定在 `MiuiFreeFormGestureController#needForegroundPin`，
> 本模块同时兼容两种接口名。

本模块把该判定改为 true（可按白名单过滤），贴边小窗因此继续在前台运行，进程也不会被冻结。
白名单模式下会读取 Task 上的包名，精确到单个应用。

模块实际挂上的钩子（system_server 内，日志标签 `HyperFreeform`）：

    hooked com.android.server.wm.MiuiFreeFormManagerServiceStub#getMiuiFreeformIsForegroundPin -> true
    hooked com.android.server.wm.MiuiFreeFormManagerService#getMiuiFreeformIsForegroundPin -> true
    hooked com.android.server.wm.MiuiFreeformGestureController#needForegroundPin -> true
    hooked com.android.server.wm.Task#setMiuiFreeformIsForegroundPin(boolean)

---

## 使用

1. 安装 APK 后，在 LSPosed 中启用模块，作用域只需勾选 **系统框架（android / system_server）**；
2. 打开模块 App 设置开关：
   - **贴边小窗保持前台运行**：总开关，默认开启；
   - **仅对白名单应用生效**：开启后只对白名单里的应用生效（默认关闭，即全局生效）；
3. 改完设置后点「重启作用域」（root），等系统框架重启完成即可生效。

配置保存在模块 App 的 SharedPreferences（`edgepin`）里，通过 LSPosed 的
`xposedsharedprefs` 声明跨进程读取。

---

## 源码结构

    source/app/src/main/java/com/mcode/hyperfreeform/
        HyperFreeformEntry.java        模块入口，只在 android（system_server）里挂钩
        core/HyperFreeformCore.java    安装入口
        core/ForegroundPinHook.java    核心：强制「贴边是否保持前台」判定为 true
        core/HyperFreeformConfig.java  配置读取（XSharedPreferences）
        core/HyperFreeformLog.java     日志
        ui/MainActivity.java           设置界面
        ui/AppListActivity.java        白名单选择

---

## 已删除的功能（v1.6.x 及之前）

- 应用内从屏幕底部上滑进入小窗（含手势通道、贴边/小窗目标切换）；
- 任务中心卡片以小窗打开、任务中心拖拽进入小窗；
- 小米桌面探针与任务中心 API 清单输出。

这些功能在 HyperOS 4 上的自由窗口实现位于 `/system_ext/framework/Miui-WindowManager-Shell.jar`，
且只被 SystemUI 加载，因此实现成本与稳定性代价都很高，现已整体移除。

---

## 构建

需要 JDK 17 与 Android SDK（compileSdk 36）。

    cd source
    ./gradlew assembleRelease

产物在 `source/app/build/outputs/apk/release/app-release.apk`。

### 签名材料

签名信息不放在版本库里：

- `source/keystore.properties`（本地，已被 .gitignore 忽略）
- `source/keystore/`（本地，已被 .gitignore 忽略）

参考 `source/keystore.properties.example`：

    storeFile=keystore/edgepin.jks
    storePassword=你的口令
    keyAlias=你的别名
    keyPassword=你的口令

没有这两个文件时脚本仍可构建，只是产物不带签名。

### 推送到 GitHub（无需本地安装 git）

`tools/push-to-github.ps1` 用 GitHub REST API 直接建库并上传源码，令牌从环境变量读取：

    $env:GITHUB_TOKEN = "<你的 Personal Access Token>"
    powershell -ExecutionPolicy Bypass -File tools/push-to-github.ps1

加 `-DryRun` 可以先看会上传哪些文件。结果会写到仓库根目录的 `.github-push-result.txt`。
