# Permafrost

Freezes Android apps and keeps their icons in the app drawer. Needs Android 12 or later.

## Modes

- **Root:** freezes apps when the phone locks and keeps them frozen. Works again by itself after a reboot.
- **[Shizuku](https://shizuku.rikka.app):** the same without root. Shizuku may need starting again after a reboot.
- **Basic:** needs neither. An accessibility service taps Force Stop in each app's settings, so it only works
  while the phone is unlocked and you ask it to. Opening an app unfreezes it.

Android 17 blocks Basic mode while Advanced Protection is on.

## What freezing does with root or Shizuku

1. Suspends the app, so it can't open, notify or play sound.
2. Force-stops it, so Android doesn't start it for jobs, alarms or push messages.
3. Watches for anything that starts it anyway, then stops it again (3 times in 10 minutes at most).

Suspending alone doesn't stop an app from running, and a disabled app disappears from the drawer. The
watcher covers the gap between the two: a frozen app can run for about 3 seconds before it is stopped.

## How it works

`engine/Engine.kt` runs in its own root or shell process, started through libsu or Shizuku, and keeps
running when the app is closed. It follows Android's event log for process starts, screen changes and
package changes, so it never polls. The app only stores settings and shows the interface.

- Root and Shizuku both suspend as `com.android.shell`, so either can undo what the other froze.
- The engine waits before stopping an app. Android restarts an app that is stopped while its caller waits.
- When Permafrost is uninstalled, the engine unfreezes the listed apps, restores their settings and exits.
- "Limit Background Use" is off by default because it also ends foreground services such as music.
- The engine outlives app updates, so the app restarts it after every update.

Basic mode has no separate process. `system/ForceStopService.kt` does the work inside the app, and switching to it
first undoes what the engine did, because it couldn't do that later.

## Building

```bash
nix develop
./gradlew :app:assembleDebug :app:testDebugUnitTest
```

Release builds are signed with the key in `$XDG_DATA_HOME/android/permafrost/` (or `$PERMAFROST_SIGNING`), which
holds `release.p12` and a `keystore.properties` with `storeFile`, `keyAlias` and `password`. Without it they
come out unsigned. Losing the key means the app can never be updated without reinstalling it.

The flake accepts the [Android SDK licence](https://developer.android.com/studio/terms).

## Releasing

[release-please](https://github.com/googleapis/release-please) keeps a release PR open with the next version and
changelog, based on the commit messages. Merging it tags the release, then CI builds the signed APK and attaches it.
Never edit `version.txt` or `CHANGELOG.md` by hand.

CI signs with two repository secrets: `SIGNING_KEY` (`release.p12` in base64) and `SIGNING_PROPERTIES` (the contents
of `keystore.properties`).

## Testing

Debug builds install as a separate app, "Permafrost Debug". Don't let both manage the same apps.

`uiautomator` turns off accessibility services while it runs, so use screenshots to test Basic mode.

`:dummy` is an app to freeze while testing. This starts it in the background, which the watcher should stop:

```bash
adb shell content query --uri content://io.github.viicslen.permafrost.dummy
```

## License

[MIT](LICENSE)
