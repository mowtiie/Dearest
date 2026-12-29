# Building Dearest

You need the Android SDK with platform 36.1 and JDK 17 or newer. Gradle itself runs on JDK 21 and downloads it if it is missing. The app runs on Android 10 (API 29) and later.

## Debug builds

```sh
./gradlew :app:assembleDebug        # debug APK in app/build/outputs/apk/debug/
./gradlew :app:testDebugUnitTest    # unit tests
./gradlew :app:lintDebug            # Android Lint
```

Debug builds install as `com.mowtiie.dearest.debug`, beside any released copy.

## Instrumented tests

The tests that open the encrypted database need an emulator or device:

```sh
./gradlew :app:connectedDebugAndroidTest
```

This runs on every connected device and removes the debug app afterwards, along with its journal. Use an emulator, and disconnect any phone with a debug build you care about.

## Release builds

`./gradlew :app:assembleRelease` shrinks the app with R8. To sign it, describe your key in `keystore.properties` at the root of the project:

```properties
storeFile=/path/to/keystore.jks
storePassword=your-password
keyAlias=your-alias
keyPassword=your-password
```

Use forward slashes in `storeFile`. Git ignores this file and keystores; keep a copy of both somewhere safe, because an installed app can only be updated by a build signed with the same key. Without `keystore.properties` the release APK is built unsigned.

The version is set in `gradle.properties` (`appVersionCode` and `appVersionName`).

Keep `app/build/outputs/mapping/release/mapping.txt` from every build you publish. It is needed to read [crash reports](CRASH_REPORTS.md) from that build, and the next build overwrites it.
