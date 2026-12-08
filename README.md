<div align="center">

# 📲 RootInstaller

### Install any APK bundle, your way.

**Install `.apk`, `.xapk`, `.apks` and `.apkm` files through root or Shizuku,**
with split APKs in one session, OBB files copied for you, and the installer package name you choose.

![Android 8.0+](https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-Compose-7F52FF?logo=kotlin&logoColor=white)
![Material 3](https://img.shields.io/badge/Material-3-6750A4)
![No ads](https://img.shields.io/badge/ads-none-2EA44F)
![No internet](https://img.shields.io/badge/internet-not%20used-2EA44F)

[**🌐 Landing page**](https://aswew2432.github.io/PlayStamp/) ·
[**⬇️ Download v1.0.0**](https://github.com/aswew2432/PlayStamp/releases/tag/v1.0.0) ·
[**📦 Source code**](https://github.com/aswew2432/PlayStamp)

<br>

<img src="docs/screenshot-install.png" alt="RootInstaller Install screen" width="320">

<sub>Illustrative mockup of the Install screen, not a capture from a real device.</sub>

</div>

---

## ✨ What it does

| | |
|---|---|
| 📦 **Bundles and splits** | Reads `manifest.json` or `info.json` and installs the base APK plus every split in a single session. |
| 🔐 **Root or Shizuku** | Uses `su` through libsu, or Shizuku's shell service. Status cards show whether each is ready. |
| 🏷️ **Custom installer name** | Set it to `com.android.vending`, `com.google.android.packageinstaller`, or none, and the app checks what was recorded. |
| 📂 **OBB copy** | OBB files inside an XAPK are copied to `/sdcard/Android/obb/<package>/` after a successful install. |
| 🕑 **History** | Lists your third-party apps with their installer. Reinstall or uninstall from the list. |
| 🎨 **Material 3 design** | Dynamic color on Android 12+, light, dark and AMOLED themes, and a fallback palette everywhere else. |

## 🧭 Screens

- **Install:** pick a file with **Select file**. You see the icon, name, package, version, size and every split. **Install** shows a progress indicator and a live log.
- **History:** your third-party apps, each with its current installer. **Reinstall** and **Uninstall** are on every row.
- **Settings:** install method (Root or Shizuku), installer package name with quick chips, and toggles for `-r`, `-d`, `-g`, all users, uninstall first, and auto-delete after install.

## ⚙️ How an install works

1. **Pick a file.** It's copied into app cache. Bundles are unpacked there.
2. **Stage the splits.** Files are copied to `/data/local/tmp/rootinstaller/`, so the root or shell user can read them.
3. **Create a session:** `pm install-create -i <installer> [-r] [-d] [-g]`
4. **Write each split:** `pm install-write -S <size> <session> <name> <path>`
5. **Commit and verify:** `pm install-commit`, then `pm list packages -i` confirms the installer. On failure the session is abandoned and the error is shown.

## 📋 Requirements

| Mode | You need |
|---|---|
| **Root** | A rooted device with Magisk, KernelSU or similar. Grant `su` to RootInstaller when prompted. |
| **Shizuku** | [Shizuku](https://shizuku.rikka.app/) running through wireless debugging or adb. Tap **Request permission** in the app. No root needed. |

Android 8.0 (API 26) or newer for both.

> **Note:** the installer name is only the value recorded by `pm install -i`. Apps that check Google Play directly, such as with Play Integrity, can still tell they were not installed from Play.

## ⬇️ Install the app

1. Open the [**v1.0.0 release**](https://github.com/aswew2432/PlayStamp/releases/tag/v1.0.0) and download `RootInstaller-v1.0.0-debug.apk`.
2. Open it on your phone and allow installs from your file manager or browser when Android asks.

The release APK is a **debug build** for testing, signed with the debug key.

## 🛠️ Build it yourself without a PC

1. Push this repository to GitHub.
2. Open the **Actions** tab and wait for **Build debug APK** to finish.
3. Download the **RootInstaller-debug** artifact from that run.

Pushing a tag such as `v1.0.0` also creates a GitHub Release with the APK attached.

## 🗂️ Project layout

| Path | Contents |
|---|---|
| `app/src/main/java/.../core/` | Install engine, root and Shizuku backends, APK and bundle parser |
| `app/src/main/java/.../ui/` | Compose screens (Install, History, Settings) and theme |
| `app/src/main/aidl/` | Shizuku user-service interface |
| `docs/` | Landing page (`index.html`), screenshot, and `SOURCE_LISTING.md` with every file in full |

---

<div align="center">

Made with Kotlin and Jetpack Compose · [Landing page](https://aswew2432.github.io/PlayStamp/) · [Releases](https://github.com/aswew2432/PlayStamp/releases)

</div>
