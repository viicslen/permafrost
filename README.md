# Permafrost

Freezes Android apps and keeps their icons in the app drawer. Tapping a frozen app offers to unpause it.
Needs Android 12 or later, and either root or [Shizuku](https://shizuku.rikka.app).

## What freezing does

1. Suspends the app, so it can't open, notify or play sound.
2. Force-stops it, so Android doesn't start it for jobs, alarms or push messages.
3. Watches for anything that starts it anyway, then stops it again (3 times in 10 minutes at most).

Suspending alone doesn't stop an app from running, and a disabled app disappears from the drawer. The
watcher covers the gap between the two: a frozen app can run for about 3 seconds before it is stopped.

## How it works

`engine/Engine.kt` runs in its own root or shell process, started through libsu or Shizuku, and keeps
running when the app is closed. It follows Android's event log for process starts, screen changes and
package changes, so it never polls. The app only stores settings and shows the interface.

- Both modes suspend as `com.android.shell`, so either can undo what the other froze.
- The engine waits before stopping an app. Android restarts an app that is stopped while its caller waits.
- When Permafrost is uninstalled, the engine unfreezes the listed apps, restores their settings and exits.
- "Limit Background Use" is off by default because it also ends foreground services such as music.
- The engine outlives app updates, so the app restarts it after every update.

## Building

```bash
nix develop
./gradlew :app:assembleDebug :app:testDebugUnitTest
```

Release builds are signed with the key in `$XDG_DATA_HOME/android/permafrost/` (or `$PERMAFROST_SIGNING`), which
holds `release.p12` and a `keystore.properties` with `storeFile`, `keyAlias` and `password`. Without it they
come out unsigned. Losing the key means the app can never be updated without reinstalling it.

Debug builds install as a separate app, "Permafrost Debug". Don't let both manage the same apps.

The flake accepts the [Android SDK licence](https://developer.android.com/studio/terms).

`:dummy` is an app to freeze while testing. This starts it in the background, which the watcher should stop:

```bash
adb shell content query --uri content://io.github.viicslen.permafrost.dummy
```
