# Crash reports

When Dearest crashes it saves a plain-text report in its private storage. After the next unlock it offers to copy the report, export it to a file or dismiss it. Nothing is sent anywhere, and the report is deleted once it is copied, exported or dismissed.

A report holds the time, thread, package name, app version, device manufacturer and model, Android version and stack trace. Error messages are left out, because they can quote what was typed, such as a search.

Only uncaught Java errors are recorded: not native crashes or "app isn't responding" freezes. Only the latest crash is kept. If the app crashes on every start before it is unlocked, the report cannot be reached through the app.

## Decoding a report from a release

Release builds are shrunk by R8, which renames classes and methods. The mapping file of the same build turns the names back. Each GitHub release includes it as `mapping-<version>.txt`.

1. Save the report to a file, for example `crash.txt`.
2. Find its `Version:` line and download the mapping file of that version.
3. Run `retrace`, from the Android SDK's command-line tools (`cmdline-tools/latest/bin`):

   ```sh
   retrace mapping-1.0.txt crash.txt            # retrace.bat on Windows
   ```

Android Studio can do the same with **Code > Analyze Stack Trace**.
