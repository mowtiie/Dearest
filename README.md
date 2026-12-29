<div align="center">

<img src="metadata/en-US/images/icon.png" alt="Dearest icon" width="160" height="160">

# Dearest

**Your diary. Your device. Nobody else's.**

Dearest is a free, open-source diary for Android with a Material 3 interface. It works fully offline, and every entry is encrypted on your device with a passphrase only you know. There is no account and no server, and nobody, including the developer, can read your journal or recover a forgotten passphrase.

![License: GPL v3](https://img.shields.io/badge/License-GPLv3-blue.svg)

</div>

## Features

* **Encrypted, with no recovery:** your whole journal is encrypted with AES-256 (via SQLCipher) and keyed by your passphrase. There is no reset and no backdoor, which is what makes the privacy real.
* **Fully offline:** Dearest requests no internet permission, so it cannot send your data anywhere. You can check this in your system's app settings.
* **App lock:** auto-lock after a time you choose, and a growing delay after repeated wrong passphrases. Fingerprint or face unlock is optional and always falls back to your passphrase.
* **Hidden from view:** a privacy screen covers the app the moment you switch away, and screenshots and screen recording are blocked unless you allow them.
* **Notebooks and tags:** keep separate diaries, and add tags that cut across them.
* **Search, filter and sort:** full-text search with notebook and tag filters, sorted by newest, oldest or title.
* **Calendar:** see the days you wrote on, and open any day's entries.
* **Autosave and undo:** drafts save as you type, and a deleted entry can be undone right away.
* **Daily reminder:** an optional nudge to write, at a time you choose.
* **Backup and export:** an encrypted backup protected by a password you choose, or an export to plain text, CSV or JSON.
* **Made for tablets too:** the journal beside the editor, and the calendar beside the day's entries.
* **Themes:** light and dark, three contrast levels and optional dynamic color.
* **Private crash reports:** saved on your device without anything from your journal, and never sent automatically.

## Screenshots

### Phone

<p align="center">
  <a href="metadata/en-US/images/phoneScreenshots/screenshot_1.jpg"><img width="200" alt="Unlock screen" src="metadata/en-US/images/phoneScreenshots/screenshot_1.jpg"></a>
  <a href="metadata/en-US/images/phoneScreenshots/screenshot_2.jpg"><img width="200" alt="Journal list" src="metadata/en-US/images/phoneScreenshots/screenshot_2.jpg"></a>
  <a href="metadata/en-US/images/phoneScreenshots/screenshot_3.jpg"><img width="200" alt="Entry editor with tags" src="metadata/en-US/images/phoneScreenshots/screenshot_3.jpg"></a>
</p>

<p align="center">
  <a href="metadata/en-US/images/phoneScreenshots/screenshot_4.jpg"><img width="200" alt="Calendar" src="metadata/en-US/images/phoneScreenshots/screenshot_4.jpg"></a>
  <a href="metadata/en-US/images/phoneScreenshots/screenshot_5.jpg"><img width="200" alt="Notebooks" src="metadata/en-US/images/phoneScreenshots/screenshot_5.jpg"></a>
  <a href="metadata/en-US/images/phoneScreenshots/screenshot_6.jpg"><img width="200" alt="Settings" src="metadata/en-US/images/phoneScreenshots/screenshot_6.jpg"></a>
</p>

### Tablet

<p align="center">
  <a href="metadata/en-US/images/tenInchScreenshots/screenshot_1.jpg"><img width="400" alt="Journal list beside the entry editor on a tablet" src="metadata/en-US/images/tenInchScreenshots/screenshot_1.jpg"></a>
  <a href="metadata/en-US/images/tenInchScreenshots/screenshot_2.jpg"><img width="400" alt="Calendar beside the day's entries on a tablet" src="metadata/en-US/images/tenInchScreenshots/screenshot_2.jpg"></a>
</p>

## Getting started

You need Android 10 or later. There's no account to create and no server to set up.

1. Choose a passphrase of at least 8 characters. It is the only key to your journal, so pick one you won't forget.
2. Tap the add button in the journal to write your first entry. It saves as you type.
3. Create an encrypted backup under **Settings**, **Back up & export**, and keep it somewhere safe.

The [privacy policy](PRIVACY.md) covers what is stored and what can leave the app. [docs/SPEC.md](docs/SPEC.md) explains how the encryption works. To build the app yourself, see [docs/BUILDING.md](docs/BUILDING.md).

## Download

Download the latest `.apk` from the [Releases](https://github.com/mowtiie/Dearest/releases) page, and see the [changelog](CHANGELOG.md) for what's new. Each release also has a `.asc` signature file, so you can check that the APK is the one the developer published. [docs/VERIFYING.md](docs/VERIFYING.md) has the steps and the key fingerprints.

The `mapping-<version>.txt` file in each release is only needed to read [crash reports](docs/CRASH_REPORTS.md).

## License

This project is licensed under the GNU General Public License v3.0. See the [LICENSE](LICENSE) file for details.
