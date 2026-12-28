# Building Ultimate Launcher
An Android launcher on top of Launcher3 from Android 16.

## What you need
- JDK 21, in `JAVA_HOME` or in `~/Android/jdk`
- The Android SDK in `ANDROID_HOME` or `~/Android/Sdk`, with platform 37.2 and build-tools 37.0.0
- About 8 GB of memory, and 5 GB of free space

## Build and install
```
ultimate/build.sh --debug             # debug build, installs beside the release one
ultimate/build.sh --debug --install   # build, then install on a phone connected by USB
ultimate/build.sh                     # signed release build
```
The APK is in `build/outputs/apk/baseWithQuickstepUltimate`.

A release build needs your own signing key, in a file `keystore.properties` in the main folder. Git ignores this file:
```
storeFile=/path/to/key.jks
storePassword=...
keyAlias=...
keyPassword=...
```
Android only installs an update that has the same key as the app on the phone. So a build of yours can't replace one from
the releases page: remove that one first, and save a backup in its settings before you do.

## Tests
The tests run on an emulator or a phone with root, in the debug app:
```
ultimate/test/tests.sh build   # builds the app and the tests
ultimate/test/tests.sh         # backups, imports, earlier home screens, modes and themes
ultimate/smoke-test.sh old.apk new.apk   # does an update start, and keep the home screen?
```

## What lives where
- `ultimate/src`: our own code, one package for each part of the launcher. New code belongs here
- `ultimate/res`, `ultimate/AndroidManifest.xml`: icon and app name
- `base/res`: texts, layouts and pictures that our code uses. `values/ultimate_strings.xml` has the texts that aren't translated yet
- `base/src`: four classes with old names. Android remembers these names for the accessibility service and for placed widgets
- `src`, `quickstep`, `res`, `wmshell`, `systemUI`: Launcher3 and what it needs from Android, with changes for our code
- `ultimate/androidTest`: automatic tests for what must never go wrong, like backups
- `ultimate/test`: helpers for tests on the emulator
- `build.gradle`: the version, in the flavor `ultimate`

Other apps can add results to the search: see [`ADDONS.md`](ADDONS.md).
