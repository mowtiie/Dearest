<div align="center">

<img src="metadata/en-US/images/icon.png" alt="Dearest icon" width="160" height="160">

# Dearest

**Your diary. Your device. Nobody else's.**

Dearest is a free, open-source diary for Android with a Material 3 interface. It works fully offline, and every entry is encrypted on your device. Add a passphrase and only you can open it. There is no account and no server, and nobody, including the developer, can read your journal or recover a forgotten passphrase.

![License: GPL v3](https://img.shields.io/badge/License-GPLv3-blue.svg)

</div>

## Features

* **Encrypted:** your whole journal is encrypted with AES-256 (via SQLCipher). Without a passphrase its key is held by the Android Keystore.
* **Fully offline:** Dearest requests no internet permission, so it cannot send your data anywhere. You can check this in your system's app settings.
* **App lock, if you want it:** set a passphrase to get auto-lock after a time you choose, a growing delay after wrong attempts, and fingerprint or face unlock. There is no reset and no backdoor, which is what makes the privacy real.
* **Hidden from view:** the privacy screen covers the app when you switch away and blocks screenshots and screen recording. You can turn it off.
* **Notebooks and tags:** keep separate diaries, and add tags that cut across them.
* **Search, filter and sort:** full-text search with notebook and tag filters, sorted by newest, oldest or title. Notebooks and tags can be searched and sorted too, and the order you choose is remembered.
* **Calendar:** see the days you wrote on, open any day's entries, and jump back to today.
* **Autosave and undo:** drafts save as you type, and a deleted entry can be undone right away.
* **Daily reminder:** an optional nudge to write, at a time you choose.
* **Backup and restore:** an encrypted backup protected by a password you choose, or an export to plain text, CSV or JSON. Backups and JSON exports can be imported again.
* **Made for tablets too:** the journal beside the editor, and the calendar beside the day's entries.
* **Themes:** light and dark, three contrast levels and optional dynamic color.
* **Private crash reports:** saved on your device without anything from your journal, and never sent automatically.

## Screenshots

### Phone

<p align="center">
  <a href="metadata/en-US/images/phoneScreenshots/screenshot-1.jpg"><img width="200" alt="Journal list" src="metadata/en-US/images/phoneScreenshots/screenshot-1.jpg"></a>
  <a href="metadata/en-US/images/phoneScreenshots/screenshot-2.jpg"><img width="200" alt="Entry editor with a notebook and tags" src="metadata/en-US/images/phoneScreenshots/screenshot-2.jpg"></a>
  <a href="metadata/en-US/images/phoneScreenshots/screenshot-3.jpg"><img width="200" alt="Full-text search" src="metadata/en-US/images/phoneScreenshots/screenshot-3.jpg"></a>
  <a href="metadata/en-US/images/phoneScreenshots/screenshot-4.jpg"><img width="200" alt="Filtering by notebook and tags" src="metadata/en-US/images/phoneScreenshots/screenshot-4.jpg"></a>
</p>

<p align="center">
  <a href="metadata/en-US/images/phoneScreenshots/screenshot-5.jpg"><img width="200" alt="Calendar" src="metadata/en-US/images/phoneScreenshots/screenshot-5.jpg"></a>
  <a href="metadata/en-US/images/phoneScreenshots/screenshot-6.jpg"><img width="200" alt="Notebooks" src="metadata/en-US/images/phoneScreenshots/screenshot-6.jpg"></a>
  <a href="metadata/en-US/images/phoneScreenshots/screenshot-7.jpg"><img width="200" alt="Setting a passphrase" src="metadata/en-US/images/phoneScreenshots/screenshot-7.jpg"></a>
  <a href="metadata/en-US/images/phoneScreenshots/screenshot-8.jpg"><img width="200" alt="Journal in the dark theme" src="metadata/en-US/images/phoneScreenshots/screenshot-8.jpg"></a>
</p>

### Tablet

<p align="center">
  <a href="metadata/en-US/images/tenInchScreenshots/screenshot-1.jpg"><img width="400" alt="Journal list beside the entry editor on a tablet" src="metadata/en-US/images/tenInchScreenshots/screenshot-1.jpg"></a>
  <a href="metadata/en-US/images/tenInchScreenshots/screenshot-2.jpg"><img width="400" alt="Calendar beside the day's entries on a tablet" src="metadata/en-US/images/tenInchScreenshots/screenshot-2.jpg"></a>
</p>

## Getting started

You need Android 10 or later. There's no account to create and no server to set up.

1. Open Dearest and tap the add button in the journal to write your first entry. It saves as you type.
2. To lock your journal, set a passphrase of at least 8 characters under **Settings**, **Security**. It cannot be recovered, so pick one you won't forget.
3. Create an encrypted backup under **Settings**, **Export**, and keep it somewhere safe.

The [privacy policy](PRIVACY.md) covers what is stored and what can leave the app. [docs/SPEC.md](docs/SPEC.md) explains how the encryption works. To build the app yourself, see [docs/BUILDING.md](docs/BUILDING.md).

## Download

Download the latest `.apk` from the [Releases](https://github.com/mowtiie/Dearest/releases) page, and see the [changelog](CHANGELOG.md) for what's new. Each release also has a `.asc` signature file, so you can check that the APK is the one the developer published. [docs/VERIFYING.md](docs/VERIFYING.md) has the steps and the key fingerprints.

The `mapping-<version>.txt` file in each release is only needed to read [crash reports](docs/CRASH_REPORTS.md).

## License

This project is licensed under the GNU General Public License v3.0. See the [LICENSE](LICENSE) file for details.
