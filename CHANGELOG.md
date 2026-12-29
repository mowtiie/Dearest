# Changelog

All notable changes to this project are documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/).

## [Unreleased]

## [1.1] - 2026-12-30

### Added

- The passphrase is now optional. Dearest opens straight into the journal, and you can set, change or remove a passphrase in Settings. If you already have one, nothing changes.
- A navigation drawer (a rail on wide screens), with Tags as its own page.
- A menu on the journal's add button to create an entry, a notebook or a tag.
- Search and sort on the Tags page, which now shows how many entries have each tag.
- Import reads a plain JSON export as well as an encrypted backup.
- The license has its own page.
- Undo for a deleted entry, for 8 seconds.
- Drafts save by themselves while you write, and when you change the tags or notebook.
- Two-pane layouts on tablets and other wide screens: the journal list beside the editor, and the calendar beside the day's entries.
- Backups and exports include tags, and restoring a backup brings them back.
- The order chosen for the journal, notebooks and tags is remembered.
- A Today button in the calendar.
- A new entry opens ready for typing.
- A link to the privacy policy under About in Settings.

### Changed

- The editor has open, borderless fields, like a note app. Notebook and tags are chosen from searchable sheets, where you can also create them.
- Journal, Notebooks and Tags have a Material search bar that opens a full search view.
- Entries, notebooks and tags are shown as grouped list items.
- The passphrase is set, changed and removed in a bottom sheet.
- Settings: app lock moved into Security, and Backup and restore has Import and Export in place of a separate screen.
- "Privacy screen" and "Allow screenshots" are now one setting. If you had allowed screenshots, they stay allowed.
- Lock now moved from Settings to the menu, and shows when you have a passphrase.
- Search uses a full-text index, and lists load only the start of each entry, so large journals open and search faster.
- The calendar loads only the month and day it shows.
- The journal says when nothing matches your search or filters, instead of looking empty.
- Content keeps a readable width on large screens.
- The keyboard's Done button unlocks, and the dialogs for naming a notebook or tag open with the keyboard up.
- The APK is smaller: it no longer supports 32-bit Intel devices.
- Updated SQLCipher to 4.22.0.
- Calendar days are described to screen readers, and small buttons are easier to tap.

### Fixed

- An editor that Android restored in the background could save over its entry, or save a new entry twice.
- The "No entries on this day" message in the calendar is centered.
- The Theme, Contrast and Auto-lock choices use the same dialog colors as the rest of the app.
- Deleting a notebook while searching now counts and offers every notebook, not only the ones found.
- If the app locked while you were choosing where to save, a backup or export was saved empty and reported as successful. It now waits for you to unlock, then saves.
- New entries were silently discarded when no notebook was selected.
- The unlock screen now covers whichever screen is open when the app locks.
- Deleting a notebook that had entries showed no list of notebooks to move them to.
- An entry could be lost if saving it failed, or if the notebook or tag you were filtering by had been deleted. The editor now stays open when a save fails.
- Saving a backup or export over a longer file left part of the old file at its end.
- A journal that cannot be opened now shows a message instead of crashing.
- Tapping a reminder returns to the screen you had open, and reminders follow changes to the clock and time zone.
- A tag can be renamed to change only its capitals.
- The calendar kept marking the old day as today after midnight.
- The journal no longer flashes "No entries yet" while loading, and goes to the top after a new entry or a change of order.
- Screens keep clear of the camera cutout and navigation bar when turned sideways.

### Security

- Dialogs and the filter sheet are now blocked from screenshots and screen recording too.
- Changing the device's date no longer shortens the wait after wrong passphrases.
- Wrong passphrases entered while changing the passphrase count towards the wait.
- Passphrases, passwords and keys are wiped from memory also when an operation fails.
- Crash reports leave out error messages, which could quote what you typed.
- Backup files are checked against size and format limits before they are opened.
- The keyboard is asked not to learn from entries, notebook and tag names or searches.
- All app data is explicitly excluded from cloud backup and device-to-device transfer.

## [1.0] - 2026-07-15

First release: an encrypted, offline diary with notebooks, tags, search, a calendar, biometric unlock, auto-lock, a daily reminder, and encrypted backups or plain exports.

[Unreleased]: https://github.com/mowtiie/Dearest/compare/v1.1...HEAD
[1.1]: https://github.com/mowtiie/Dearest/compare/v1.0...v1.1
[1.0]: https://github.com/mowtiie/Dearest/releases/tag/v1.0
