<div align="center">
  <img src="app/src/main/res/drawable/ic_aperture_logo.png" alt="Styflix Logo" width="112" height="112" />
  <h1>Styflix</h1>
  <p>A fast, minimal Android &amp; Android TV media hub built with Kotlin and Jetpack Compose.</p>
  <p>
    <a href="https://github.com/StylixXD/Styflix/releases/latest"><img src="https://img.shields.io/badge/Release-v1.2.0-191A1D?style=flat-square&logo=android&logoColor=F2F2F2" alt="Version 1.2.0" /></a>
    <img src="https://img.shields.io/badge/Kotlin-2.1.20-191A1D?style=flat-square&logo=kotlin&logoColor=F2F2F2" alt="Kotlin" />
    <img src="https://img.shields.io/badge/Compose-Material%203-191A1D?style=flat-square&logo=jetpackcompose&logoColor=F2F2F2" alt="Jetpack Compose" />
    <img src="https://img.shields.io/badge/Android-8.0%2B%20%7C%20TV-191A1D?style=flat-square" alt="Android 8.0+ and TV" />
    <a href="LICENSE"><img src="https://img.shields.io/badge/License-GPL--3.0-191A1D?style=flat-square" alt="GPL-3.0" /></a>
  </p>
</div>

---

## Overview

**Styflix** is a standalone Android client for discovering, organizing, downloading, and playing movies, TV series, anime, manga, and novels across phones, tablets, and Android TV / Google TV.

This repository contains **only the open-source app client**—no copyrighted media, streams, or third-party addon bundles are included.

---

## Why Styflix?

- **Clean monochromatic UI:** Near-black surfaces (`#08090B` / `#0D0E10`), subtle hairline borders (`#303135`), and sharp typography that stays easy on the eyes on OLED screens—no clutter or loud gradients.
- **Three switchable styles:** **Classic** (default flat editorial dark mode), **Glass** (smoked translucent panels), and **M3 Expressive** (layered tonal depth with spring motion).
- **Phone, Tablet & TV ready:** Single-handed bottom dock on phones, adaptive multi-column grids on tablets, and full D-pad navigation with high-contrast focus rings on Android TV.
- **Works locally with zero login:** Watchlist, favorites, watch history, continue watching, and offline downloads all run on-device out of the box.

---

## Features

- **Unified Discovery:** Browse across Movies, Series, Anime, Manga, and Novels with instant search, recent queries, genre filters, and sorting.
- **Quick-Peek Preview:** Long-press any poster card to preview rating, year, category, and synopsis with one-tap **Watch** without leaving the feed.
- **Built-in Player (Media3 / ExoPlayer):** Supports HLS, DASH, MP4, MKV, and local files with quality selection, audio tracks, styled subtitles (`.srt`/`.vtt`), playback speed, aspect ratios, manual **Skip Intro/Outro** pill, sleep timer, and Picture-in-Picture.
- **Touch & TV Gestures:** Vertical swipes for brightness/volume, press-and-hold for 2× speed, and remote seek keys on Android TV.
- **External Player Support:** Send any stream directly to VLC, MX Player, or any installed video app.
- **Dedicated Downloads Tab:** Top-level **Downloads** screen with a live device storage bar, pause/resume queue control, Wi-Fi-only toggle, parallel episode limit, and clean deduplicated resolution options (`2160p`, `1080p`, `720p`, `480p`, `360p`).
- **Manga & Novel Readers:** Built-in chapter image reader and customizable text reader with saved reading progress.
- **Safety & Privacy:** Strict NSFW content filter toggle, tracker host blocking, local JSON backup/export, and rotating diagnostics logs.
- **Optional Cloud Sync:** Plug in your own Firebase `google-services.json` to enable Google Sign-In, Firestore sync, and up to 6 profiles.

---

## Tech Stack

| Layer | Stack |
| --- | --- |
| Language | Kotlin `2.1.20` (JVM 17) |
| UI | Jetpack Compose (`BOM 2025.05.00`), Material 3, Navigation Compose |
| Media | AndroidX Media3 (`ExoPlayer 1.6.1`), Picture-in-Picture |
| Architecture & DI | MVVM (`StateFlow` / Coroutines), Hilt `2.56.1` + KSP |
| Storage | Room `2.7.1`, DataStore Preferences, Coil `2.7.0` |
| Optional Sync | Firebase Auth, Credential Manager, Cloud Firestore (`BoM 34.0.0`) |
| Build | Gradle Kotlin DSL (`AGP 8.9.1`), R8 Full Mode |

---

## Building From Source

### Requirements
- JDK 17 and Android SDK 35 (`minSdk 26`, `targetSdk 35`)
- A Firebase `google-services.json` placed in `app/` matching `com.stylixxd.styflix` (for a local-only build without Google Sign-In, a valid placeholder config with a `client_type: 3` OAuth entry works)

### Commands

```bash
# Unit tests
./gradlew :app:testDebugUnitTest

# Debug APK
./gradlew assembleDebug

# Safe-only Debug APK (NSFW filtering locked on)
./gradlew assembleDebug -PsafeOnly=true

# Minified Release APK
./gradlew assembleRelease
```

---

## Disclaimer

Styflix is an open-source media player and reader client. It does not host, bundle, or distribute any media content or third-party addons. Users are solely responsible for the sources they connect and for complying with local laws.

---

## Maintainer & License

**Ashu (`@StylixXD`)**
- GitHub: [github.com/StylixXD/Styflix](https://github.com/StylixXD/Styflix)
- Telegram: [@StylixXD](https://t.me/StylixXD) · [@Sparkifyy](https://t.me/Sparkifyy)
- Discord: `not.just.ashh`

Licensed under the [GNU General Public License v3.0](LICENSE).
