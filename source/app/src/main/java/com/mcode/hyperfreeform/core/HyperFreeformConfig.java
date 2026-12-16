package com.mcode.hyperfreeform.core;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

import de.robv.android.xposed.XSharedPreferences;

/**
 * 模块配置。配置保存在模块 App 的 SharedPreferences 中，
 * 通过 XSharedPreferences（配合 LSPosed 的 xposedsharedprefs 声明）跨进程读取。
 * 读取失败时退回默认行为：全局启用。
 */
public final class HyperFreeformConfig {

    private static final String PACKAGE_NAME = "com.mcode.hyperfreeform";
    public static final String PREFS_NAME = "edgepin";

    /** 总开关：是否强制贴边小窗保持前台 */
    public static final String KEY_ENABLED = "enabled";
    /** 是否只对白名单应用生效 */
    public static final String KEY_WHITELIST_MODE = "whitelist_mode";
    /** 白名单（包名集合） */
    public static final String KEY_WHITELIST = "whitelist";

    private static final long CACHE_MS = 3000L;

    public static final class Config {
        public final boolean enabled;
        public final boolean whitelistMode;
        public final Set<String> whitelist;

        Config(boolean enabled, boolean whitelistMode, Set<String> whitelist) {
            this.enabled = enabled;
            this.whitelistMode = whitelistMode;
            this.whitelist = whitelist;
        }
    }

    private static volatile Config sCached;
    private static volatile long sCachedAt;

    private HyperFreeformConfig() {
    }

    public static Config get() {
        long now = System.currentTimeMillis();
        Config cached = sCached;
        if (cached != null && now - sCachedAt < CACHE_MS) {
            return cached;
        }
        synchronized (HyperFreeformConfig.class) {
            cached = sCached;
            if (cached != null && now - System.currentTimeMillis() - sCachedAt < CACHE_MS) {
                return cached;
            }
            Config fresh = read();
            sCached = fresh;
            sCachedAt = System.currentTimeMillis();
            if (cached == null || cached.enabled != fresh.enabled
                    || cached.whitelistMode != fresh.whitelistMode
                    || !cached.whitelist.equals(fresh.whitelist)) {
                HyperFreeformLog.i("config enabled=" + fresh.enabled
                        + " whitelistMode=" + fresh.whitelistMode
                        + " whitelist=" + fresh.whitelist.size());
            }
            return fresh;
        }
    }

    private static Config read() {
        try {
            XSharedPreferences prefs = new XSharedPreferences(PACKAGE_NAME, PREFS_NAME);
            prefs.reload();
            boolean enabled = prefs.getBoolean(KEY_ENABLED, true);
            boolean whitelistMode = prefs.getBoolean(KEY_WHITELIST_MODE, false);
            Set<String> list = prefs.getStringSet(KEY_WHITELIST, Collections.<String>emptySet());
            Set<String> whitelist = new HashSet<>();
            if (list != null) {
                whitelist.addAll(list);
            }
            return new Config(enabled, whitelistMode, whitelist);
        } catch (Throwable t) {
            HyperFreeformLog.e("read preferences failed, fallback to defaults", t);
            return new Config(true, false, Collections.<String>emptySet());
        }
    }
}
