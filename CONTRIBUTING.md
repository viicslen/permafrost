# Contributing

## Building

```bash
nix develop
./gradlew :app:assembleDebug :app:testDebugUnitTest
```

Release builds are signed with the key in `$XDG_DATA_HOME/android/permafrost/` (or `$PERMAFROST_SIGNING`), which
holds `release.p12` and a `keystore.properties` with `storeFile`, `keyAlias` and `password`. Without it they
come out unsigned. Losing the key means the app can never be updated without reinstalling it.

The flake accepts the [Android SDK license](https://developer.android.com/studio/terms).

## Testing

Debug builds install as a separate app, "Permafrost Debug". Don't let both manage the same apps.

`uiautomator` turns off accessibility services while it runs, so use screenshots to test Basic mode.

`:dummy` is an app to freeze while testing. This starts it in the background, which the watcher should stop:

```bash
adb shell content query --uri content://io.github.viicslen.permafrost.dummy
```

## Releasing

[release-please](https://github.com/googleapis/release-please) keeps a release PR open with the next version and
changelog, based on the commit messages. Merging it tags the release, then CI builds the signed APK and attaches it.
Never edit `version.txt` or `CHANGELOG.md` by hand.

CI doesn't run on release PRs, so the required check stays pending and only an admin can merge them:
`gh pr merge <number> --squash --admin`.

CI signs with two repository secrets: `SIGNING_KEY` (`release.p12` in base64) and `SIGNING_PROPERTIES` (the contents
of `keystore.properties`).

## Code map

Paths are under `app/src/main/java/io/github/viicslen/permafrost/`.

| Path | What it does |
| --- | --- |
| `engine/Engine.kt` | Freezes apps and watches them, in its own root or shell process |
| `engine/EngineClient.kt` | Connects the app to the engine through libsu, Shizuku or accessibility |
| `system/ForceStopService.kt` | Does the work in Basic mode, inside the app |
| `system/EngineJob.kt` | Runs anything that needs the engine while the app is closed |
| `data/` | Settings, the list of apps and the activity log |
| `ui/` | The interface, in Jetpack Compose |

Things that look odd but are on purpose:

- Root and Shizuku both suspend as `com.android.shell`, so either can undo what the other froze.
- The engine waits before stopping an app. Android restarts an app that is stopped while its caller waits.
- The engine outlives app updates, so the app restarts it after every update.
- When Permafrost is uninstalled, the engine unfreezes the listed apps, restores their settings and exits.
- "Limit Background Use" is off by default because it also ends foreground services such as music.
- Receivers never wait for the engine. libsu connects through a broadcast, and Android delivers those one at a time.
- Switching to Basic mode first undoes what the engine did, because Basic couldn't do that later.
