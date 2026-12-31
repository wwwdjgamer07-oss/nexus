# JNA and the generated bindings find each other by name, from native code.
-keep class com.sun.jna.** { *; }
-keep class * implements com.sun.jna.** { *; }
-keep class org.nexus.app.core.ffi.** { *; }
# Desktop-only parts of JNA.
-dontwarn java.awt.**
