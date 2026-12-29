# Changelog

All notable changes to this project are documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/).

## [Unreleased]

### Added

- Undo for a deleted entry, for 8 seconds.
- Drafts save by themselves while you write, and when you change the tags or notebook.
- Two-pane layouts on tablets and other wide screens: the journal list beside the editor, and the calendar beside the day's entries.
- Backups and exports include tags, and restoring a backup brings them back.

### Changed

- Search uses a full-text index, and lists load only the start of each entry, so large journals open and search faster.
- The calendar loads only the month and day it shows.
- The journal says when nothing matches your search or filters, instead of looking empty.
- Content keeps a readable width on large screens.
- Calendar days are described to screen readers, and small buttons are easier to tap.

### Fixed

- If the app locked while you were choosing where to save, a backup or export was saved empty and reported as successful. It now waits for you to unlock, then saves.
- New entries were silently discarded when no notebook was selected.
- The unlock screen now covers whichever screen is open when the app locks.

### Security

- Dialogs and the filter sheet are now blocked from screenshots and screen recording too.
- Changing the device's date no longer shortens the wait after wrong passphrases.
- Passphrases, passwords and keys are wiped from memory also when an operation fails.
- Crash reports leave out error messages, which could quote what you typed.
- Backup files are checked against size and format limits before they are opened.
- The keyboard is asked not to learn from entries, notebook and tag names or searches.
- All app data is explicitly excluded from cloud backup and device-to-device transfer.

## [1.0] - 2026-07-15

First release: an encrypted, offline diary with notebooks, tags, search, a calendar, biometric unlock, auto-lock, a daily reminder, and encrypted backups or plain exports.

[Unreleased]: https://github.com/mowtiie/Dearest/compare/v1.0...HEAD
[1.0]: https://github.com/mowtiie/Dearest/releases/tag/v1.0
