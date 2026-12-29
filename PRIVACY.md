# Dearest Privacy Policy

Effective 29 December 2026

This policy covers version 1.1 and later of the Dearest diary app for Android, developed by mowtiie.

## In short

Dearest has no accounts, ads, analytics or tracking, and the developer runs no server. The app does not request the internet permission, so it cannot send your data anywhere. Your journal stays on your device, encrypted. The developer cannot read it or recover it.

A passphrase is optional. Without one, **anyone who has your unlocked phone can open Dearest and read your journal**. With one, the journal opens only for someone who knows it, or who passes the fingerprint or face unlock you turned on.

## What stays on your device

- **Your journal:** entries, notebooks and tags, in a database encrypted with AES-256.
- **Your key:** stored only in wrapped form. Without a passphrase, a key held by Android's Keystore on your device opens it. With one, only your passphrase, or your fingerprint or face if you turn that on, can open it. The passphrase itself is never stored.
- **Your settings:** such as theme, auto-lock time and reminder time. These are not encrypted, but contain nothing from your journal.

There is no way to reset a forgotten passphrase. Without it, or a backup whose password you know, your entries cannot be recovered. Without a passphrase, your journal depends on a key that never leaves the device, so keep a backup in case the device or that key is lost.

## Fingerprint and face unlock

If you turn this on, Android checks your fingerprint or face. Dearest never receives or stores them; it only learns whether the check passed.

## Permissions

| Permission | Why |
|---|---|
| Biometrics | Fingerprint or face unlock, if you turn it on |
| Notifications | The daily reminder, if you turn it on. It never shows anything from your journal |
| Alarms | Showing the reminder at the time you choose |
| Run at startup | Setting the reminder again after your device restarts |

## Files and text that leave the app

Your data leaves Dearest only when you choose to take it out:

- **Encrypted backups** are protected by a password you choose and saved where you choose.
- **Plain exports** (text, CSV or JSON) are not encrypted. Anyone who can open the file can read it.
- **Sharing or copying** text gives it to the app you pick, or to the clipboard.

If the place you save to is synced by another app or service, that service's policy applies. Android's own cloud backup and device-to-device transfer do not include Dearest's data.

Dearest asks your keyboard not to learn from what you write, but the keyboard is a separate app and decides whether to follow that.

## Files you bring in

Import reads only the file you pick. Dearest checks it and copies what it holds into your journal.

## Crash reports

If the app crashes, it saves a report on your device. Nothing is sent automatically. The report holds the time, app version, device model, Android version and technical details of the error, and nothing from your journal. You can copy it, save it or discard it.

## Links

Links in Settings open in your browser, and the sites they lead to have their own policies.

## Deleting your data

You can delete entries, notebooks and tags in the app. Clearing the app's storage or uninstalling Dearest removes everything it holds. Files you exported stay until you delete them yourself.

## Children

Dearest does not collect personal information from anyone, including children.

## Changes and contact

Changes to this policy are published on this page with a new effective date. Questions can be raised at <https://github.com/mowtiie/Dearest/issues>.
