# Dearest: product and architecture spec

A private, offline, open-source (GPLv3) diary for Android with a Material 3 interface.
Package `com.mowtiie.dearest` · minSdk 29 (Android 10) · target SDK 36 · compile SDK 36.1 · one app module (`:app`).

## Decisions

| Topic | Decision |
|---|---|
| Language | Java 11 |
| UI | XML layouts with ViewBinding, Material 3, Navigation component for the tabs |
| Architecture | MVVM with `AndroidViewModel` and `LiveData`; no dependency injection framework |
| Storage | SQLCipher database with hand-written DAOs; settings in SharedPreferences |
| Search | SQLite FTS5 inside the encrypted database |
| Network | None. The app does not request the internet permission |
| Recovery | None. A forgotten passphrase means the journal is lost |
| System backup | Excluded from cloud backup and device transfer; data moves only through the user's own backup file |
| Crash reports | Saved to a local file and offered on next launch; never sent |
| License | GPLv3 |

## Out of scope

Internet access, accounts, sync, analytics, ads and any form of passphrase recovery.

## Architecture

```
Activities, fragments, adapters
  │
ViewModels (LiveData)
  │
DearestRepository (one background thread)
  │
EntryDao, NotebookDao, TagDao → DearestDatabase (SQLCipher)

DearestApp: locking · KeyManager · BiometricGate · BackupManager · DisplayPrefs
```

| Package | Contents |
|---|---|
| `backup` | export and import, JSON, CSV and plain text formats |
| `crash` | crash handler and report dialog |
| `data` | `db` (schema and upgrades), `dao`, `model`, `repository` |
| `display` | theme and privacy settings, secure windows, the privacy screen |
| `notification` | daily reminder and its rescheduling after a reboot |
| `security` | keys, encryption, biometrics, lockout |
| `ui` | `activities`, `fragments`, `adapters`, `viewmodel`, and shared dialog and inset helpers |

The repository keeps one refresh signal each for entries, notebooks, tags and entry-tag links, so a write reloads only the lists it can affect. While the journal is locked, reads return empty values and writes report a failure.

## Security model

- **Database key.** A random 256-bit key encrypts the database. It is created once, at setup, and never changes.
- **Passphrase.** At least 8 characters. PBKDF2-HMAC-SHA256 with 600,000 iterations and a 16-byte salt turns it into a second key, which encrypts ("wraps") the database key with AES-256-GCM. Only the salt, the iteration count and the wrapped key are stored. Changing the passphrase rewraps the same database key, so entries are not re-encrypted.
- **Biometrics (optional).** A second copy of the database key is wrapped by an Android Keystore key that requires a strong biometric for every use and is invalidated when the enrolled biometrics change. The passphrase always works.
- **Lockout.** The first 5 wrong passphrases are free. After that each failure adds 30 seconds to the wait: 30, 60, 90 and so on. The wait uses the elapsed-time clock, so changing the date has no effect, and a reboot restarts it.
- **Auto-lock.** After the app leaves the screen: immediately, or after 1 (default), 5 or 15 minutes. Locking closes the database, wipes the key from memory and covers every screen with the unlock screen.
- **Memory.** Key, passphrase and password arrays are overwritten after use, also when an operation fails.
- **Screen.** Screenshots and screen recording are blocked in every activity, dialog and sheet unless the user allows them. The privacy screen covers the app when it loses focus.
- **Keyboard.** Fields for journal text, notebook and tag names and searches ask the keyboard not to learn from them.

## Data model (version 3)

- `notebooks`: `_id`, `uuid` (unique), `name`, `description`, `position`, `created_at`
- `entries`: `_id`, `uuid` (unique), `notebook_uuid`, `title`, `body`, `created_at`, `updated_at`; indexed by notebook, creation and update time
- `entries_fts`: FTS5 index of `title` and `body`, kept in step with `entries` by triggers
- `tags`: `_id`, `uuid` (unique), `name` (unique, ignoring case), `created_at`
- `entry_tags`: `entry_uuid`, `tag_uuid`; both cascade on delete

Upgrades: 2 added tags; 3 added `notebooks.description`. Foreign keys are enforced. Times are Unix milliseconds.

A new journal starts with one notebook. The last notebook cannot be deleted from the app, and a notebook with entries can only be deleted after moving them. A deleted entry can be restored for 8 seconds; its copy is held in memory only and dropped when the app locks.

## Backup and export

- **Encrypted backup** (`.dearest`): a JSON envelope (format `dearest-backup`, version 1) with the salt, the iteration count and an AES-256-GCM payload. Its key comes from a password chosen for that backup, separate from the passphrase.
- **Payload** (format `dearest`, version 2): notebooks, tags, and entries with their tag ids. Version 1 had no tags and still imports.
- **Restore** either replaces everything or merges by id. When merging, the entry edited last wins, and tags with the same name are joined.
- Backup files are treated as untrusted: at most 64 MB, with limits on the iteration count, salt and payload checked before any key is derived.
- **Plain export** to JSON, CSV or text is unencrypted and warns first.
- If the app locks while the user is choosing where to save, the export waits and runs after the next unlock. A backup password stays in memory until then and is wiped if the screen is closed. A locked journal is never exported.

## Navigation

`MainActivity` holds the bottom navigation and four tabs:

| Tab | Leads to |
|---|---|
| Journal | entry editor, filter sheet |
| Notebooks | dialogs to add, edit, move entries and delete |
| Calendar | entry editor |
| Settings | change passphrase, manage tags, backup and export |

The entry editor opens the tag picker. The unlock screen covers any screen when the app locks. On screens at least 600dp in smallest width and 720dp wide, Journal and Calendar use two panes and the editor opens beside the list.

## Permissions

| Permission | Use |
|---|---|
| `USE_BIOMETRIC` | optional fingerprint or face unlock |
| `POST_NOTIFICATIONS` | the optional daily reminder |
| `SCHEDULE_EXACT_ALARM` | a reminder at the exact time; without it the time is approximate |
| `RECEIVE_BOOT_COMPLETED` | setting the reminder again after a restart |

## Versions

- **1.0** (15 July 2026): first release.
- **1.1**: in progress. What is already done is under "Unreleased" in the [changelog](../CHANGELOG.md); the rest of its scope is open.
