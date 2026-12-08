# RootInstaller

RootInstaller is an Android app that installs APK files on your phone using **root (su)** or **Shizuku**.
It handles normal `.apk` files and bundles (`.xapk`, `.apks`, `.apkm`), installs all their split APKs in one
session, and can record a chosen **installer package name** (default `com.android.vending`), so the app looks
as if it came from Google Play.

![RootInstaller install screen (illustrative mockup)](docs/screenshot-install.png)

> The image above is an AI-generated mockup of the Install screen, not a capture from a real device.
> It shows the layout and the kind of information the app displays.

## What it does

| Screen | What you can do |
|---|---|
| **Install** | Pick a file with **Select file**. The app shows the icon, name, package, version, size and every split. **Install** runs the install and shows a live log. It also reports whether the installer recorded on the device matches your choice. |
| **History** | Lists your third-party apps with the installer each one was recorded with. **Reinstall** re-runs the install from the APKs on the device. **Uninstall** removes the app (with confirmation). |
| **Settings** | Pick the install method (Root or Shizuku). Set the installer package name, with quick chips for `com.android.vending`, `com.google.android.packageinstaller`, and `none`. Toggle: replace existing (`-r`), allow downgrade (`-d`), grant all permissions (`-g`), install for all users, uninstall first, auto-delete the APK after install. Choose theme (system, light, dark), AMOLED black, and dynamic color. |

The top of the Install screen shows two status cards:
- **Root: available / not available**
- **Shizuku: running / not running / permission needed**, with a button to request access.

## How the install works

1. The picked file is copied to the app cache.
2. `.xapk`, `.apks` and `.apkm` files are unzipped. The app reads `manifest.json` / `info.json` to find the base APK and the splits. OBB files are kept for copying later.
3. The files are copied to `/data/local/tmp/rootinstaller/` so the root or shell user can read them.
4. The app runs the session install:
   - `pm install-create -i <installer> [-r] [-d] [-g]`
   - `pm install-write -S <size> <session> <name> <path>` for each split
   - `pm install-commit <session>`
   
   If any step fails, it runs `pm install-abandon` and shows the error.
5. OBB files, if any, are copied to `/sdcard/Android/obb/<package>/`.
6. The app runs `pm list packages -i <package>` to confirm which installer was recorded.

## Requirements

- Android 8.0 or newer (API 26+).
- **Root mode:** a rooted device with a superuser manager (Magisk, KernelSU, or similar) that grants `su` to RootInstaller.
- **Shizuku mode:** the [Shizuku](https://shizuku.rikka.app/) app, started through wireless debugging or adb. Grant RootInstaller permission when it asks.

## Install the app

1. Go to the [Releases](../../releases) page and download `RootInstaller-<version>-debug.apk`.
2. Open it on your phone. Allow installs from your file manager or browser when Android asks.

## Build it yourself without a PC

1. Push this repository to GitHub.
2. Open the **Actions** tab and wait for **Build debug APK** to finish.
3. Download the **RootInstaller-debug** artifact from that run.

Pushing a tag such as `v1.0.0` also creates a GitHub Release with the APK attached.

## Notes and limits

- The installer name is only the value recorded by `pm install -i`. Apps that check Google Play directly (for example with Play Integrity) can still tell that they were not installed from Play.
- The release APK is a **debug build**, signed with the debug key. It is meant for testing, not for distribution through a store.
- This app does not use the internet. It has no ads and no analytics.

## Project layout

- `app/src/main/java/com/playstamp/rootinstaller/core/` — install engine, root and Shizuku backends, APK/bundle parser
- `app/src/main/java/com/playstamp/rootinstaller/ui/` — Compose screens (Install, History, Settings) and theme
- `app/src/main/aidl/` — Shizuku user-service interface
- `docs/SOURCE_LISTING.md` — full source of every file in one document
