# Shizuku UserService and generated AIDL stubs are loaded by the shell process by class name.
-keep class com.playstamp.rootinstaller.core.ShizukuShellService { *; }
-keep class com.playstamp.rootinstaller.shizuku.** { *; }
-keep class rikka.shizuku.** { *; }

# Keep Shizuku's AIDL-generated binder classes intact.
-keepclassmembers class * implements android.os.IInterface {
    public *;
}
