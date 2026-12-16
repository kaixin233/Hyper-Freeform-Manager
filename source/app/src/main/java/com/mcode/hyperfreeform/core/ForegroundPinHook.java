package com.mcode.hyperfreeform.core;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;

/**
 * 核心 Hook：让「贴边小窗」在贴边后继续以前台方式运行。
 *
 * <p>HyperOS 4（Android 17，V816）上，贴边窗口是否保持前台的判定不在
 * {@code MiuiFreeFormGestureController#needForegroundPin}（该方法在本版本已不存在），
 * 而是在自由窗口管理服务里：
 *
 * <pre>
 * com.android.server.wm.MiuiFreeFormManagerServiceStub
 *     boolean getMiuiFreeformIsForegroundPin(int taskId)   // 判定
 *     void     setMiuiFreeformIsForegroundPin(int taskId, boolean)
 * com.android.server.wm.Task
 *     void setMiuiFreeformIsForegroundPin(boolean)          // Task 上的标记位
 * </pre>
 *
 * <p>本 Hook 把判定改为 true（可按白名单过滤），贴边窗口因此保持前台运行，进程不会被冻结。
 * 白名单模式下，Task 上的标记位携带包名，可以精确到单个应用。
 */
public final class ForegroundPinHook {

    /** 本版 HyperOS 4 的真实判定所在类 */
    private static final String PRIMARY_CLASS = "com.android.server.wm.MiuiFreeFormManagerServiceStub";

    /** 兜底候选：若主类被改名，尝试其它可能承载该判定的类 */
    private static final String[] CANDIDATE_CLASSES = {
            PRIMARY_CLASS,
            "com.android.server.wm.MiuiFreeFormManagerService",
            "com.android.server.wm.MiuiFreeFormGestureController",
            "com.android.server.wm.MiuiFreeformServiceStub",
            "com.android.server.wm.MiuiFreeFormActivityStack",
            "com.android.server.wm.MiuiMultiWinManagerService",
    };

    /** 需要强制为 true 的判定方法名（返回 boolean） */
    private static final String[] PREDICATE_NAMES = {
            "getMiuiFreeformIsForegroundPin",
            "needForegroundPin",
            "isForegroundPin",
    };

    /** Task 上承载贴边标记的方法 */
    private static final String TASK_FLAG_SETTER = "setMiuiFreeformIsForegroundPin";

    /** taskId -> 包名（由 Task 上的标记位方法记录，用于白名单判定） */
    private static final Map<Integer, String> sTaskPackages = new ConcurrentHashMap<>();

    private static boolean sInstalled;

    private ForegroundPinHook() {
    }

    static void install(ClassLoader classLoader) {
        if (classLoader == null || sInstalled) {
            return;
        }
        sInstalled = true;

        boolean hooked = false;
        for (String name : CANDIDATE_CLASSES) {
            Class<?> clazz = findClass(classLoader, name);
            if (clazz == null) {
                continue;
            }
            hooked |= hookPredicates(clazz, name);
        }
        hooked |= hookTaskFlag(classLoader);

        if (!hooked) {
            HyperFreeformLog.i("foreground-pin predicate not found:"
                    + " MIUI/HyperOS 版本或类名与预期不同");
        }
    }

    /** 强制判定返回 true 的 Hook */
    private static boolean hookPredicates(Class<?> clazz, String label) {
        boolean hooked = false;
        Method[] methods;
        try {
            methods = clazz.getDeclaredMethods();
        } catch (Throwable t) {
            return false;
        }
        for (final Method method : methods) {
            if (!isPredicateName(method.getName())) {
                continue;
            }
            Class<?> returnType = method.getReturnType();
            if (returnType != boolean.class && returnType != Boolean.class) {
                continue;
            }
            String signature = clazz.getName() + "#" + method.getName();
            try {
                XposedBridge.hookMethod(method, new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        if (!shouldForce(param.args)) {
                            return;
                        }
                        param.setResult(Boolean.TRUE);
                    }
                });
                hooked = true;
                HyperFreeformLog.i("hooked " + signature + " -> true");
            } catch (Throwable t) {
                HyperFreeformLog.e("failed to hook " + signature, t);
            }
        }
        return hooked;
    }

    /**
     * Task 上的贴边标记位：这里能拿到包名，白名单可以精确到应用。
     * 同时记录 taskId -> 包名，供判定方法使用。
     */
    private static boolean hookTaskFlag(ClassLoader classLoader) {
        Class<?> taskClass = findClass(classLoader, "com.android.server.wm.Task");
        if (taskClass == null) {
            return false;
        }
        Method[] methods;
        try {
            methods = taskClass.getDeclaredMethods();
        } catch (Throwable t) {
            return false;
        }
        for (final Method method : methods) {
            if (!TASK_FLAG_SETTER.equals(method.getName())) {
                continue;
            }
            Class<?>[] params = method.getParameterTypes();
            if (params.length != 1 || (params[0] != boolean.class && params[0] != Boolean.class)) {
                continue;
            }
            try {
                XposedBridge.hookMethod(method, new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        Object task = param.thisObject;
                        if (task == null) {
                            return;
                        }
                        String pkg = readTaskPackage(task);
                        Integer taskId = readTaskId(task);
                        if (pkg != null && taskId != null) {
                            sTaskPackages.put(taskId, pkg);
                        }
                        HyperFreeformConfig.Config config = HyperFreeformConfig.get();
                        if (!config.enabled) {
                            return;
                        }
                        if (!config.whitelistMode) {
                            param.setResult(Boolean.TRUE);
                            return;
                        }
                        if (pkg != null && config.whitelist.contains(pkg)) {
                            param.setResult(Boolean.TRUE);
                        }
                    }
                });
                HyperFreeformLog.i("hooked com.android.server.wm.Task#"
                        + method.getName() + "(boolean)");
                return true;
            } catch (Throwable t) {
                HyperFreeformLog.e("failed to hook Task#" + method.getName(), t);
            }
        }
        return false;
    }

    /** 判定是否应当强制为 true */
    private static boolean shouldForce(Object[] args) {
        HyperFreeformConfig.Config config = HyperFreeformConfig.get();
        if (!config.enabled) {
            return false;
        }
        if (!config.whitelistMode) {
            return true;
        }
        String pkg = resolvePackage(args);
        if (pkg == null) {
            // 白名单模式下拿不到包名时保持原判定，避免误伤未授权应用
            return false;
        }
        return config.whitelist.contains(pkg);
    }

    /** 从入参解析包名：优先使用已记录的 taskId -> 包名 */
    private static String resolvePackage(Object[] args) {
        if (args == null || args.length == 0) {
            return null;
        }
        for (Object arg : args) {
            if (arg instanceof Integer) {
                String pkg = sTaskPackages.get((Integer) arg);
                if (pkg != null) {
                    return pkg;
                }
            }
            String pkg = readPackageName(arg);
            if (pkg != null) {
                return pkg;
            }
        }
        return null;
    }

    /** 从 MiuiFreeFormActivityStack 之类的对象上取出包名（兼容旧版接口） */
    private static String readPackageName(Object stack) {
        if (stack == null) {
            return null;
        }
        String[] names = {"getStackPackageName", "getPackageName", "getAppPackageName"};
        for (String name : names) {
            try {
                Method method = stack.getClass().getMethod(name);
                Object value = method.invoke(stack);
                if (value instanceof String && !((String) value).isEmpty()) {
                    return (String) value;
                }
            } catch (Throwable ignored) {
            }
        }
        for (String name : names) {
            try {
                Method method = stack.getClass().getDeclaredMethod(name);
                method.setAccessible(true);
                Object value = method.invoke(stack);
                if (value instanceof String && !((String) value).isEmpty()) {
                    return (String) value;
                }
            } catch (Throwable ignored) {
            }
        }
        return null;
    }

    /** 读取 Task 的包名 */
    private static String readTaskPackage(Object task) {
        try {
            Method method = task.getClass().getMethod("getPackageName");
            Object value = method.invoke(task);
            if (value instanceof String && !((String) value).isEmpty()) {
                return (String) value;
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    /** 读取 Task 的 taskId */
    private static Integer readTaskId(Object task) {
        try {
            Method method = task.getClass().getMethod("getId");
            Object value = method.invoke(task);
            if (value instanceof Integer) {
                return (Integer) value;
            }
        } catch (Throwable ignored) {
        }
        try {
            Field field = task.getClass().getField("taskId");
            Object value = field.get(task);
            if (value instanceof Integer) {
                return (Integer) value;
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    private static boolean isPredicateName(String name) {
        for (String candidate : PREDICATE_NAMES) {
            if (candidate.equals(name)) {
                return true;
            }
        }
        return false;
    }

    private static Class<?> findClass(ClassLoader classLoader, String name) {
        try {
            return Class.forName(name, false, classLoader);
        } catch (Throwable t) {
            return null;
        }
    }
}
