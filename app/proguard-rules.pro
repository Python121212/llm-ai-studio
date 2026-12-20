# JNI entry points are referenced from native code.
-keep class com.arm.aichat.** { *; }
-keepclassmembers class com.arm.aichat.internal.InferenceEngineImpl {
    native <methods>;
}
