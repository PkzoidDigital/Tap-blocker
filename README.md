# TapGuard

Battery-optimized, event-driven touch-blocking overlay for **TikTok Lite** (`com.zhiliaoapp.musically.go`) and any custom Android package.

## Releases & Download

- **Included APK (direct file):** [`releases/TapGuard-v1.0.apk`](releases/TapGuard-v1.0.apk) — tap the file in GitHub and click **Download raw file** to install on your Android phone.
- **Automated GitHub Releases:** Every push to `main` or version tag (`v*`) builds and publishes a downloadable `TapGuard.apk` under the **Releases** tab on the right side of this repository.

### Creating a Versioned Release Tag

```bash
git tag v1.0.0
git push origin v1.0.0
```

GitHub Actions (`.github/workflows/release-apk.yml`) automatically attaches `TapGuard.apk` and generates a direct download link in that release tag.

## How It Works

- **Event-Driven Detection:** Uses Android's `AccessibilityService` (`TYPE_WINDOW_STATE_CHANGED`, `canRetrieveWindowContent="false"`) with zero polling loops, zero timers, and zero wake locks.
- **Setup Mode (Unlocked):** Shows a draggable, resizable semi-transparent red box with a **Lock Position** button.
- **Locked Mode:** Becomes completely immovable and nearly invisible (`alpha = 0.01f`, zero icons/borders/handles) while still intercepting and blocking every tap.
- **App-Specific Visibility:** Visible only inside the selected target app (ignores `com.android.systemui` volume/notification overlays) and hidden everywhere else.

## Setup

1. Install `TapGuard.apk` on your Android device (enable *Install unknown apps* if prompted).
2. Grant **Appear on top**.
3. Enable **TapGuard App Detector** in Accessibility settings.
4. *(Recommended on Samsung One UI)* Tap **Battery** in TapGuard and choose **Unrestricted** or **Optimized**.
