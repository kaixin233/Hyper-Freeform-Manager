# 保持 Xposed 入口与核心 Hook 类
-keep class com.mcode.hyperfreeform.HyperFreeformEntry { *; }
-keep class com.mcode.hyperfreeform.core.** { *; }
-keep class com.mcode.hyperfreeform.ui.** { *; }

# 保留被反射调用的框架类成员签名
-keepclassmembers class * {
    @androidx.annotation.Keep <methods>;
}
-keepattributes Signature,InnerClasses,EnclosingMethod,*Annotation*
-dontwarn javax.annotation.**
