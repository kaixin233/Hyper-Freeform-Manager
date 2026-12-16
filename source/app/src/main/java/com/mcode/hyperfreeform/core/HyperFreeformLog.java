package com.mcode.hyperfreeform.core;

import de.robv.android.xposed.XposedBridge;

/**
 * 统一日志输出（logcat 标签：EdgePinKeep）
 */
public final class HyperFreeformLog {

    private static final String TAG = "HyperFreeform";

    private HyperFreeformLog() {
    }

    public static void i(String msg) {
        write(TAG + " [I] " + msg);
    }

    public static void e(String msg, Throwable t) {
        StringBuilder sb = new StringBuilder(TAG + " [E] " + msg);
        if (t != null) {
            sb.append('\n');
            sb.append(android.util.Log.getStackTraceString(t));
        }
        write(sb.toString());
    }

    private static void write(String msg) {
        try {
            XposedBridge.log(msg);
        } catch (Throwable ignored) {
            // 某些环境下 XposedBridge 不可用
        }
        try {
            android.util.Log.i(TAG, msg);
        } catch (Throwable ignored) {
        }
    }
}
