# Dearest: product and architecture spec

A private, offline, open-source (GPLv3) diary for Android with a Material 3 interface.
Package `com.mowtiie.dearest` · minSdk 29 (Android 10) · target SDK 36 · compile SDK 36.1 · one app module (`:app`).

## Decisions

| Topic | Decision |
|---|---|
| Language | Java 11 |
| UI | XML layouts with ViewBinding, Material 3, Navigation component for the top-level pages |
| Architecture | MVVM with `AndroidViewModel` and `LiveData`; no dependency injection framework |
| Storage | SQLCipher database with hand-written DAOs; settings in SharedPreferences |
| Search | SQLite FTS5 inside the encrypted database |
| Network | None. The app does not request the internet permission |
| Passphrase | Optional. Without one the journal is still encrypted, with the key held by the Android Keystore |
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
| `notification` | daily reminder and its rescheduling after a reboot or a change of clock or time zone |
| `security` | keys, encryption, biometrics, lockout |
| `ui` | `activities`, `fragments`, `adapters`, `viewmodel`, and shared dialog and inset helpers |

The repository keeps one refresh signal each for entries, notebooks, tags and entry-tag links, so a write reloads only the lists it can affect. While the journal is locked, reads return empty values and writes report a failure.

## Security model

- **Database key.** A random 256-bit key encrypts the database. It is created once, when the journal is first opened, and never changes. Exactly one wrapped copy of it is stored for opening the journal: by the device key or by the passphrase.
- **Without a passphrase (the default).** The database key is wrapped with AES-256-GCM by an Android Keystore key that needs no authentication, and the journal opens on its own. This protects the file, not the app: anyone holding the unlocked phone can read the journal. There is nothing to lock, so auto-lock, Lock now and biometrics are off.
- **Passphrase (optional).** At least 8 characters. PBKDF2-HMAC-SHA256 with 600,000 iterations and a 16-byte salt turns it into a second key, which wraps the database key with AES-256-GCM. Only the salt, the iteration count and the wrapped key are stored. Setting, changing or removing it rewraps the same database key, so entries are not re-encrypted. Removing it needs the current passphrase, and the device copy is checked before the passphrase copy is dropped.
- **Device key failure.** If the Keystore key cannot open the journal, the app says so and offers to try again or to start over after a confirmation. It never creates a new key over an existing journal.
- **Database failure.** If the database itself cannot be opened, the app shows the same screen instead of crashing. Nothing is deleted on its own, and with a passphrase starting over is not offered.
- **Biometrics (optional).** Only with a passphrase. A second copy of the database key is wrapped by an Android Keystore key that requires a strong biometric for every use and is invalidated when the enrolled biometrics change. The passphrase always works.
- **Lockout.** The first 5 wrong passphrases are free. After that each failure adds 30 seconds to the wait: 30, 60, 90 and so on. The wait uses the elapsed-time clock, so changing the date has no effect, and a reboot restarts it. Wrong guesses while changing or removing the passphrase count too.
- **Auto-lock.** After the app leaves the screen: immediately, or after 1 (default), 5 or 15 minutes. Locking closes the database, wipes the key from memory and covers every screen with the unlock screen.
- **Memory.** Key, passphrase and password arrays are overwritten after use, also when an operation fails.
- **Screen.** One setting, Privacy screen, on by default: it blocks screenshots and screen recording in every activity, dialog and sheet, and covers the app when it loses focus. Someone who had allowed screenshots in 1.0 starts with it off.
- **Keyboard.** Fields for journal text, notebook and tag names and searches ask the keyboard not to learn from them.

## Data model (version 3)

- `notebooks`: `_id`, `uuid` (unique), `name`, `description`, `position`, `created_at`
- `entries`: `_id`, `uuid` (unique), `notebook_uuid`, `title`, `body`, `created_at`, `updated_at`; indexed by notebook, creation and update time
- `entries_fts`: FTS5 index of `title` and `body`, kept in step with `entries` by triggers
- `tags`: `_id`, `uuid` (unique), `name` (unique, ignoring case), `created_at`
- `entry_tags`: `entry_uuid`, `tag_uuid`; both cascade on delete

Upgrades: 2 added tags; 3 added `notebooks.description`. Foreign keys are enforced. Times are Unix milliseconds.

A new journal starts with one notebook. The last notebook cannot be deleted from the app, and a notebook with entries can only be deleted after moving them. A deleted entry can be restored for 8 seconds; its copy is held in memory only and dropped when the app locks.

The editor closes only once its text is stored; if saving fails it stays open and says so. The order chosen for the journal, notebooks and tags is kept in SharedPreferences.

## Backup and export

- **Encrypted backup** (`.dearest`): a JSON envelope (format `dearest-backup`, version 1) with the salt, the iteration count and an AES-256-GCM payload. Its key comes from a password chosen for that backup, separate from the passphrase.
- **Payload** (format `dearest`, version 2): notebooks, tags, and entries with their tag ids. Version 1 had no tags and still imports.
- **Export** asks for an encrypted backup or a plain file. **Import** takes either kind of file that can be read back: an encrypted backup or a plain JSON export.
- **Importing** either replaces everything or merges by id. When merging, the entry edited last wins, and tags with the same name are joined.
- Imported files are treated as untrusted: at most 64 MB; limits on the iteration count, salt and payload are checked before any key is derived; the format name, version and required lists are checked before the journal is touched; and a file that would leave no notebook cannot replace it. A failed import changes nothing.
- **Plain export** to JSON, CSV or text is unencrypted and warns first.
- If the app locks while the user is choosing a file, the export or import waits and runs after the next unlock. A backup password stays in memory until then and is wiped if the screen is closed. A locked journal is never exported.

## Navigation

`MainActivity` holds a navigation drawer, or a navigation rail on wide screens, with five pages. Journal, Notebooks and Tags have a search bar in place of a title bar, which opens a search view over the page. The pages are:

| Page | Leads to |
|---|---|
| Journal | entry editor, filter sheet, and a menu to create an entry, notebook or tag |
| Notebooks | dialogs to add, edit, move entries and delete |
| Tags | search, sort by name or use, dialogs to add, rename and delete |
| Calendar | entry editor; a Today button |
| Settings | sheets to set, change or remove the passphrase; import and export; license; privacy policy (in the browser) |

The menu also has Lock now while a passphrase is set. The entry editor opens sheets to pick or create the notebook and tags. The unlock screen covers any screen when the app locks. On screens at least 600dp in smallest width and 720dp wide, the rail replaces the drawer, Journal and Calendar use two panes and the editor opens beside the list.

## Permissions

| Permission | Use |
|---|---|
| `USE_BIOMETRIC` | optional fingerprint or face unlock |
| `POST_NOTIFICATIONS` | the optional daily reminder |
| `SCHEDULE_EXACT_ALARM` | a reminder at the exact time; without it the time is approximate |
| `RECEIVE_BOOT_COMPLETED` | setting the reminder again after a restart |

## Versions

- **1.0** (15 July 2026): first release.
- **1.1**: optional passphrase, drawer navigation, new editor and settings. Details are under "Unreleased" in the [changelog](../CHANGELOG.md).
