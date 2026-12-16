package com.mcode.hyperfreeform;

import com.mcode.hyperfreeform.core.HyperFreeformCore;
import com.mcode.hyperfreeform.core.HyperFreeformLog;

import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

/**
 * 模块入口（Legacy Xposed API，兼容所有 LSPosed 版本）。
 *
 * <p>本模块只保留「贴边小窗保持前台运行」这一项功能，
 * 因此只在系统框架（android / system_server）里挂钩。
 */
public class HyperFreeformEntry implements IXposedHookLoadPackage {

    @Override
    public void handleLoadPackage(XC_LoadPackage.LoadPackageParam lpparam) {
        if (lpparam == null || lpparam.classLoader == null) {
            return;
        }
        String pkg = lpparam.packageName;
        // 心跳：出现这一行说明模块确实被加载进该进程
        HyperFreeformLog.i("module loaded: pkg=" + pkg + " pid=" + android.os.Process.myPid());
        if (HyperFreeformCore.TARGET_PACKAGE.equals(pkg)) {
            HyperFreeformLog.i("system_server loaded, installing framework hooks");
            HyperFreeformCore.installFramework(lpparam.classLoader);
        }
    }
}
