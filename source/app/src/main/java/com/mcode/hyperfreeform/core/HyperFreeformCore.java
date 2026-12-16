package com.mcode.hyperfreeform.core;

/**
 * Hook 安装入口。
 *
 * <p>本模块只做一件事：让已经处于「贴边小窗」状态的应用继续以前台方式运行，
 * 不被 HyperOS 冻结、不被推到后台。
 *
 * <p>该判定位于系统框架（system_server）内部：
 * {@code com.android.server.wm.MiuiFreeFormManagerServiceStub#getMiuiFreeformIsForegroundPin(int)}，
 * 因此只需要 android 这一个作用域。
 */
public final class HyperFreeformCore {

    /** 系统框架（system_server） */
    public static final String TARGET_PACKAGE = "android";

    private static final Object LOCK = new Object();
    private static boolean sFrameworkInstalled;

    private HyperFreeformCore() {
    }

    /** 系统框架：贴边小窗保持前台 */
    public static void installFramework(ClassLoader classLoader) {
        synchronized (LOCK) {
            if (sFrameworkInstalled) {
                return;
            }
            sFrameworkInstalled = true;
        }
        try {
            ForegroundPinHook.install(classLoader);
        } catch (Throwable t) {
            HyperFreeformLog.e("install framework hooks failed", t);
        }
    }
}
