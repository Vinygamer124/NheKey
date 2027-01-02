# NheKey

A lightweight Android keyboard written in Kotlin, with an iOS-inspired look.

## Features
- Light and dark mode (follows the system), SF Pro Display typeface
- Vietnamese (Telex) and 30 other Latin-script languages, plus Russian, Ukrainian, Bulgarian, Serbian, Greek, Arabic, Persian, Urdu, Hebrew, Hindi, Bengali, Tamil, Thai, Korean, Japanese and Chinese, switched with the globe key
- Next-word and prefix suggestions, clipboard paste bar
- Optional swipe typing
- Silent on-device learning: plausible new words are suggested after three uses; nothing is shown or asked
- The internet permission is used only to download dictionaries (English is built in); nothing typed is sent, and nothing is learned in password or incognito fields
- Material 3 settings screen

## Build and release
Push to `main` or push a `v*` tag. GitHub Actions builds the APK and attaches it to a Release.
Releases are signed with a fixed key. Add the repository secrets `KEYSTORE_BASE64` (PKCS12 file, alias `nhekey`)
and `KEYSTORE_PASSWORD` before building. Never commit the keystore.

## Install
Install the APK, open NheKey, enable the keyboard, then select it.

## Dictionary data
Derived from [Vietnamese Wikipedia](https://vi.wikipedia.org) and [English Wikipedia](https://en.wikipedia.org)
(dump 2026-12-01), licensed under [CC BY-SA 4.0](https://creativecommons.org/licenses/by-sa/4.0/).
The packed files in `dict` are shared under the same license.
Only `en.bin` stays in the repository. To add or update another language, push its file into `dict/`:
the workflow uploads it to the `dict` release and then removes it from the branch (run `git pull` afterwards).
For a local build, run that workflow step first. Regenerate them with `python tools/pack.py input.json output.bin`.

## Chinese and Japanese data
The workflow runs `python3 tools/cjk.py`, which downloads [Unihan](https://www.unicode.org/charts/unihan.html) (Unicode License),
[rime-essay](https://github.com/rime/rime-essay), [rime-stroke](https://github.com/rime/rime-stroke),
[Make Me a Hanzi](https://github.com/skishore/makemeahanzi) graphics (Arphic Public License) and the
[Mozc](https://github.com/google/mozc) open-source dictionary (BSD and others). Check each licence before distributing.

## Dictionaries for other scripts
`dict/` also holds ru, uk, bg, sr, sr-latn, el, he, fa, ur, hi, bn, ar, ta, ko and th (gzipped), and `dict/roman/`
the Latin spellings for hi, bn and ta. Sources: Wikimedia (CC BY-SA 4.0), OpenSubtitles via OPUS, Tatoeba (CC BY 2.0 FR),
CC-100; spell-checked against LibreOffice dictionaries, each under its own licence.

## Font
SF Pro Display is Apple's proprietary font, and its license does not permit use in Android apps.
Replace `assets/sf.ttf` with an open font such as Inter before distributing publicly.
