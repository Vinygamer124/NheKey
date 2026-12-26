# NheKey

A lightweight Android keyboard written in Kotlin, with an iOS-inspired look.

## Features
- Light and dark mode (follows the system), SF Pro Display typeface
- Vietnamese (Telex) and English, switched with the globe key
- Next-word and prefix suggestions, clipboard paste bar
- Optional swipe typing
- Silent on-device learning: plausible new words are suggested after three uses; nothing is shown or asked
- No internet permission; nothing is learned in password or incognito fields
- Material 3 settings screen

## Build and release
Push to `main` or push a `v*` tag. GitHub Actions builds the APK and attaches it to a Release.
The APK is signed with a per-run debug key, so uninstall the old version before updating.
For in-place updates, configure your own keystore.

## Install
Install the APK, open NheKey, enable the keyboard, then select it.

## Dictionary data
Derived from [Vietnamese Wikipedia](https://vi.wikipedia.org) and [English Wikipedia](https://en.wikipedia.org)
(dump 2026-12-01), licensed under [CC BY-SA 4.0](https://creativecommons.org/licenses/by-sa/4.0/).
The packed files in `app/src/main/assets` are shared under the same license.
Regenerate them with `python tools/pack.py input.json output.bin`.

## Font
SF Pro Display is Apple's proprietary font, and its license does not permit use in Android apps.
Replace `assets/sf.ttf` with an open font such as Inter before distributing publicly.
