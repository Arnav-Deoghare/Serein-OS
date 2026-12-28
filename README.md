# Zen

A minimalist Android launcher: a clock, the few apps you chose, and everything else one swipe away.

## What it does

- **Home screen:** your chosen apps, a phone link that is always there, and a clock that opens your alarms.
- **All apps:** swipe up to search every installed app. The Go key opens the first match.
- **Opening pause:** waits 3 seconds before a distracting app opens. Tap elsewhere to cancel. It starts on for
  apps that call themselves social, video, news or games, and you can change it for each app.
- **Notification blocking:** dismisses notifications only from apps you pick, and keeps them in a list for a
  week. Calls, alarms, ongoing notifications and your phone, message and clock apps are never blocked.

| Gesture on the home screen | Action |
| --- | --- |
| Swipe up | Search all apps |
| Swipe down | Open the notification shade |
| Long-press an app | Rename, remove, change its pause, app info |
| Long-press an empty area | Settings |
| Tap the clock or date | Alarms or calendar |

Your apps, settings and notifications never leave the phone. Zen only goes online to look for its own updates on
GitHub.

### Known limits

- Android tells Zen about a notification after posting it, so a blocked one may still make a sound.
- The notification shade gesture uses a call Android does not officially support, and may do nothing on some phones.

## Updates

Zen updates itself from this repository's releases, the same way as Semicircle and Nook. Push to GitHub, and the
rest happens by itself:

| Push to | What GitHub Actions builds | Who sees it |
| --- | --- | --- |
| `main` | A stable release, such as `v0.2.0-202612281200` | Zen offers it on the home screen, checking about once a day |
| `develop` | A test build, such as `v0.2.0-dev.202612281130` | Only someone who taps **Check for updates** in Settings |

Tap **Update**, then confirm in Android's installer. The commit message is shown as what's new. To raise the
version number, edit `baseVersion` in `app/build.gradle.kts`.

### One-time setup

1. Run `create_signing_key.bat` on Windows. It makes the signing key in `.zen-keys` in your user folder and tells
   you which two secrets to add on GitHub. Back that folder up: without the key, installed copies can't be updated.
2. Push to `main` and check that a release with an APK appears on the Releases page.
3. Install that APK on your phone. Uninstall any older Zen first, because it was signed with a different key.

The first time Zen updates itself, Android asks you to allow it to install apps.

## Build

You need JDK 17 and the Android SDK (platform 34). Android Studio sets up both. On the command line, set
`ANDROID_HOME`, or create `local.properties` with your SDK path. That file is specific to your computer and is
not committed:

```properties
sdk.dir=C:/Users/you/AppData/Local/Android/Sdk
```

```sh
./gradlew installDebug        # build and install on a connected phone (gradlew.bat on Windows)
./gradlew testDebugUnitTest   # tests, no phone needed
./gradlew lintDebug
```

## Code

- `data/`: settings, the installed app list, and the rules for what may be blocked
- `ui/`: one file per screen, plus shared components and colours
- `services/`: the notification listener
- `updates/`: finding, downloading and installing new versions
