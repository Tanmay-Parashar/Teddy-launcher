# Teddy Lock

[![Build and release](../../actions/workflows/build.yml/badge.svg)](../../actions/workflows/build.yml)

A custom Android lock screen with a depth-effect clock, now-playing mode and a moving light, built with Kotlin and Jetpack Compose. It runs alongside your normal launcher.
Two apps: **Teddy Lock** and a small **companion** that supplies notifications, now-playing info and double-tap lock.

## Features

**Home**
- Editorial clock: greeting, weekday, date, 24-hour time with seconds in the wallpaper's accent color
- Your wallpaper at full brightness, with only soft edge shading for legibility
- Four-app dock of glow tiles, with notification count badges
- Double-tap an empty area to lock the screen (needs the companion)

**App drawer** (swipe up)
- Four-column grid of glow tiles whose color comes from each icon, with search
- Long-press an app: add to dock, remove, app info, uninstall

**Lock screen** (custom overlay, optional)
- Large condensed clock in a color you pick, date at the bottom, immersive (no system bars)
- Landscape while charging, or tap the time to rotate; tap the time in landscape for seconds
- "N new notifications" line, with the count from the companion
- Now-playing mode: moving album art, track, artist and progress, while charging or on demand with the music button
- Swipe up to unlock through the normal system fingerprint or PIN screen

## Project layout

```
app/        The lock screen app
  launcher/            Entry point that opens the lock settings
  launcher/lock/       Lock screen: overlay activity, foreground service, UI, setup screen
  launcher/CompanionState.kt   Receives data from the companion
companion/  Notification and media listener, accessibility lock action, setup screen
docs/       Setup and signing guides
keystore/   Signing key used when no CI secrets are set (see docs/SIGNING.md)
```

How the two apps talk: the companion sends explicit broadcasts to the launcher, and the launcher sends requests back.
Both directions are protected by a signature permission, so only apps signed with the same key can use them.

## Install

Download `TeddysLauncher.apk` and `TeddyCompanion.apk` from the
[latest release](../../releases/tag/latest). Step-by-step setup, including making it your default
launcher and the battery settings that stop the lock screen from being killed, is in
[docs/SETUP.md](docs/SETUP.md).

## Build

Every push to `main` builds both APKs on GitHub Actions and publishes them to the `latest` release.
To build locally you need JDK 17 and the Android SDK:

```
./gradlew assembleRelease
```

Signing is explained in [docs/SIGNING.md](docs/SIGNING.md).

## Limits worth knowing

- The lock screen is an overlay on top of the system keyguard. It cannot replace it, so unlocking always goes through the system screen.
- Phones with Google Play Protect may warn about the companion, because it uses notification access and an accessibility service. It is optional: without it, the notification, music and double-tap features are simply off.
- Some brands (OnePlus, Xiaomi, and others) stop background apps aggressively. See the setup guide.

## Stack

Kotlin 2.0, Jetpack Compose (Material 3), AGP 8.7, minSdk 26, targetSdk 35.
