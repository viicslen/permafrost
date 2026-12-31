<div align="center">

<img src="docs/images/icon.svg" width="112" alt="">

# Permafrost

**Freeze Android apps and keep their icons in the app drawer.**

[![CI](https://github.com/viicslen/permafrost/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/viicslen/permafrost/actions/workflows/ci.yml)
![Android 12 or later](https://img.shields.io/badge/Android-12%2B-0B2A3A?logo=android&logoColor=BDE9FF)
[![MIT license](https://img.shields.io/badge/license-MIT-0B2A3A)](LICENSE)

[**Download**](https://github.com/viicslen/permafrost/releases/latest) · [Modes](#modes) · [How it works](#how-it-works) · [Contributing](CONTRIBUTING.md)

</div>

<p align="center">
  <img src="docs/images/apps.webp" width="24%" alt="A grid of apps, with the frozen ones in gray">
  <img src="docs/images/sheet.webp" width="24%" alt="Options for one frozen app">
  <img src="docs/images/activity.webp" width="24%" alt="A log of frozen apps that tried to start">
  <img src="docs/images/settings.webp" width="24%" alt="Settings for access, automatic freezing and new apps">
</p>

Some apps never stop running in the background. Disabling them works, but it also removes them from the app drawer.
Permafrost stops them and leaves the icon where it was. Tap a frozen app and Android offers to unpause it.

## Features

- **Freezes when you lock your phone**, right away or after a delay you choose. It can skip apps that are playing
  media, navigating or downloading.
- **Keeps frozen apps stopped.** If something starts one, Permafrost stops it again and logs what started it.
- **Handles new apps** the way you want: add them, ask you each time, or leave them alone.
- **Lets you set each app's limits**, such as background use and notification access, and restores them when you
  take the app off the list.
- **Has a Freeze All tile** for Quick Settings.

## Modes

Pick one the first time you open the app. You can switch later in Settings.

| | Root | [Shizuku](https://shizuku.rikka.app) | Basic |
| --- | :---: | :---: | :---: |
| Freeze and keep the icon | ✅ | ✅ | ✅ |
| Freeze when the phone locks | ✅ | ✅ | ❌ |
| Stop frozen apps that start again | ✅ | ✅ | ❌ |
| Limit background use and notification access | ✅ | ✅ | ❌ |
| Works again by itself after a reboot | ✅ | Depends on how you start Shizuku | ✅ |
| Unfreeze an app by | Tapping it, then **Unpause app** | Tapping it, then **Unpause app** | Opening it |

**Basic** needs no special access. An accessibility service opens each app's settings page and taps **Force stop**
for you, so it only works when you ask it to and while the phone is unlocked.

## Install

1. Download the APK from the [latest release](https://github.com/viicslen/permafrost/releases/latest) and open it.
2. Choose a mode:
   - **Root:** allow Permafrost in your root manager first, because some managers don't ask.
   - **Shizuku:** install and start [Shizuku](https://shizuku.rikka.app), then allow Permafrost.
   - **Basic:** turn on Permafrost in Android's accessibility settings.
3. Tap **Add Apps** and choose what to freeze.

> [!NOTE]
> If Android blocks the accessibility switch, open Permafrost's App Info, tap ⋮, then **Allow restricted settings**.
> Android 17 always blocks it while Advanced Protection is on.

> [!TIP]
> Before uninstalling, tap **Unfreeze All**. In root mode Permafrost also unfreezes everything by itself when you
> remove it.

## How it works

With root or Shizuku, freezing an app takes three steps:

1. **Suspend it**, so it can't open, notify or play sound.
2. **Force-stop it**, so Android doesn't start it for jobs, alarms or push messages.
3. **Watch it.** If anything starts it anyway, it's stopped again after about 3 seconds, up to 3 times in 10 minutes.

Suspending alone isn't enough, because a suspended app can keep running.

The work happens in a small engine that runs separately from the app, so it keeps going when you close Permafrost.
It follows Android's event log instead of checking on a timer, so it stays idle until something happens.

## Contributing

[CONTRIBUTING.md](CONTRIBUTING.md) covers building, testing, releasing and where things are in the code.

## Credits

The interface is inspired by [Essentials](https://github.com/sameerasw/essentials), created by
[sameerasw](https://github.com/sameerasw).

## License

[MIT](LICENSE). The app includes the [Google Sans Flex](https://fonts.google.com/specimen/Google+Sans+Flex) font under the
[SIL Open Font License](app/src/main/assets/licenses/GoogleSansFlex-OFL.txt).
