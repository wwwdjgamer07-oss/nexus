# JNA and the generated bindings find each other by name, from native code.
-keep class com.sun.jna.** { *; }
-keep class * implements com.sun.jna.** { *; }
-keep class org.nexus.app.core.ffi.** { *; }
# WebRTC looks up its Java classes from native code.
-keep class org.webrtc.** { *; }
-keep class org.jni_zero.** { *; }
# Left out of the library; only for apps that load WebRTC with their own class loader.
-dontwarn org.jni_zero.JniZeroJni
# Desktop-only parts of JNA.
-dontwarn java.awt.**
