# SuiPu (随谱)

<p align="left">
  <a href="https://github.com/linqopsx/suipu/releases"><img alt="Release" src="https://img.shields.io/github/v/release/linqopsx/suipu?style=flat-square&color=10B981" /></a>
  <img alt="Platform Android 8.0+" src="https://img.shields.io/badge/Android-8.0%2B-3DDC84?style=flat-square&logo=android&logoColor=white" />
  <img alt="APK ~650 KB" src="https://img.shields.io/badge/APK-~650%20KB-6366F1?style=flat-square" />
  <img alt="Zero Dependencies" src="https://img.shields.io/badge/Dependencies-Zero-0F172A?style=flat-square" />
  <a href="./LICENSE"><img alt="License MIT" src="https://img.shields.io/badge/License-MIT-blue?style=flat-square" /></a>
</p>

<p align="left">
  <strong>English</strong> &nbsp;·&nbsp; <a href="./README.zh-CN.md">简体中文</a>
</p>

> Line up photographed sheet music pages in landscape and scroll upward smoothly at your own pace — so your hands never leave the instrument to turn pages.

**SuiPu** is a tiny, completely offline Android sheet music viewer: **no account, no server, no AI recognition, no network permission, and zero third-party runtime dependencies** (`~650 KB` APK).

---

## Why SuiPu?

When practicing with a phone on a music stand, reaching out to swipe every page breaks rhythm. Most sheet-music apps require subscriptions, logins, cloud sync, or heavy frameworks.

SuiPu focuses on doing one job well: **seamless multi-page photo auto-scrolling**, plus the minimal prep steps you actually need before playing — EXIF orientation fix, margin cropping, page reordering, and resuming where you left off.

---

## Features

- **Library**: Group multiple photos per piece; imported images are automatically EXIF-normalized and compressed to JPEG (long edge ≤ 2400px) inside app-private storage so deleting originals from your gallery never breaks your scores.
- **Organize**: Reorder pages, rotate ±90°, and crop white margins non-destructively by percentage (originals remain untouched so you can re-crop anytime).
- **Hands-Free Reader**:
  - Landscape-first, full-width continuous vertical scrolling without stitching giant bitmaps.
  - 5-second countdown before scrolling; per-piece speed (`1–80`) driven by true frame delta time (`dt`) for butter-smooth low-speed motion.
  - Adjustable inter-page gap (`0–60`, seamlessly flush at `0`).
  - Tap to pause; drag mid-scroll to temporarily reposition and continue seamlessly on release; auto-pauses on backgrounding, screen lock, or incoming calls.
  - Remembers exact `(page, offset)` across restarts and orientation changes; keeps screen awake while reading.

---

## Installation

Download `suipu-x.y.z-release.apk` from the latest [GitHub Release](https://github.com/linqopsx/suipu/releases/latest) (Android 8.0 / API 26 or higher).

---

## Build from Source

Requires **JDK 17** and **Android SDK** (`compileSdk 35`, `build-tools 35.0.0`).

```bash
git clone https://github.com/linqopsx/suipu.git
cd suipu
cp local.properties.example local.properties   # set sdk.dir
./gradlew assembleRelease                      # outputs to app/build/outputs/apk/release/
./gradlew assembleDebug lintDebug              # development & lint
```

On Windows, use `gradlew.bat`. The build depends solely on Android Gradle Plugin `8.7.3` and Kotlin `2.0.21` — **no AndroidX, no Room, no third-party runtime libraries**.

> Signing credentials are never committed to the repository. Supply `SUIPU_STORE_FILE`, `SUIPU_STORE_PASSWORD`, `SUIPU_KEY_ALIAS`, and `SUIPU_KEY_PASSWORD` via `local.properties` or environment variables for signed release builds.

---

## Architecture & Design Trade-Offs

The entire application is intentionally minimal: **one `Activity` (~600 lines) + one custom `Canvas` `View`**, with zero external runtime dependencies.

- **Custom `Canvas` over `RecyclerView`**: Sheet music is fundamentally a vertical stream of bitmaps plus a scalar scroll offset. Direct `Canvas` rendering gives exact sub-pixel delta-time scrolling control without adapter/layout overhead.
- **`AtomicFile` JSON over SQLite/Room**: A musician's active practice library holds dozens of pieces — atomic JSON persistence is simpler, crash-safe, and keeps the APK at `~650 KB`.
- **Privacy by Construction**: `AndroidManifest.xml` declares **no `INTERNET` permission** — the app physically cannot connect to the network.

```text
app/src/main/java/cn/suipu/reader/MainActivity.kt   UI, state & custom Canvas reader
app/src/main/res/                                   App resources & adaptive icon
app/src/main/AndroidManifest.xml                    Single Activity, zero network permissions
gradle/ · gradlew · gradlew.bat                     Gradle 8.9 wrapper
```

---

## Changelog, Contributing & License

- Release history: [CHANGELOG.md](./CHANGELOG.md)
- Contributing: Issues and PRs are welcome! This project values restraint (*"prefer one fewer feature over one extra layer of complexity"*). Please open an issue before proposing major features and avoid introducing third-party dependencies.
- License: [MIT](./LICENSE).
