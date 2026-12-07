# RootInstaller

Android app (Kotlin, Jetpack Compose, Material 3) that installs `.apk`, `.xapk`, `.apks` and `.apkm`
files through **Root (su)** or **Shizuku**, with a configurable installer package name
(default `com.android.vending`). No ads, no internet permission.

## Build without a PC (GitHub Actions)

1. Create a new repository on GitHub and push this project:
   ```bash
   git remote add origin https://github.com/<you>/<repo>.git
   git push -u origin HEAD:main
   ```
2. Open the **Actions** tab. The *Build debug APK* workflow runs on every push.
   You can also start it manually with **Run workflow**.
3. When the run finishes, open it and download the **RootInstaller-debug** artifact (a zip containing the APK).
4. Copy the APK to your phone and install it (allow "Install unknown apps" for your file manager).

## Requirements on the device

- **Root mode:** a rooted device with a superuser manager (Magisk, KernelSU, …) that grants `su` to this app.
- **Shizuku mode:** Shizuku installed and running (wireless debugging or adb). Grant the permission when the app asks.

## Notes

- The installer name is only the value recorded by `pm install -i`. Apps that verify
  Google Play itself (for example via Play Integrity) can still detect that they were not installed by Play.
- Split APKs are installed as one session: `install-create` → `install-write` per split → `install-commit`.
  Failures run `install-abandon` and show the error.
- OBB files from XAPK bundles are copied to `/sdcard/Android/obb/<package>/`.
