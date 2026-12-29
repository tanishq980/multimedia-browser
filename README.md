<p align="center"><img src="app/src/main/res/drawable-xhdpi/sound_tv.png" width="280" alt="sound."></p>

# Sound Studio for Android

Search for a track on Spotify, try the same search on Apple Music, and save the idea for later. Sound brings music websites and a local player together on Android phones and TV.

**1.0.0-rc14** · **2.50 MiB** signed APK (rounded) · **Release candidate** · TV verification pending

[Releases](https://github.com/tanishq980/multimedia-browser/releases) · [Architecture](docs/SOUND-ARCHITECTURE.md) · [Testing and CI](docs/VALIDATION-RC14.md) · [Build history](https://github.com/tanishq980/multimedia-browser/actions)

## A listening session

1. **Pick a service.** Open the provider menu and sign in on the provider’s own page. Try a browser tab if the embedded player is unsupported.
2. **Keep a temporary queue.** Add searches while browsing. Try the typed command “pehle Alpha phir Beta”. At the end, choose whether to save the list by mood.
3. **Switch services.** Use the track tools to repeat a search elsewhere. The new service handles playback independently.
4. **Play local files.** Choose tracks in Local Music. Adjust EQ for one song, load a timed LRC file, or set a Night timer to dim the screen and fade local audio.

### Interface gallery · archived RC1 screens

<p align="center"><img src="docs/screens-rc1/home.png" width="23%" alt="Home"> <img src="docs/screens-rc1/player.png" width="23%" alt="Local player"> <img src="docs/screens-rc1/night.png" width="23%" alt="Night timer"> <img src="docs/screens-rc1/settings.png" width="23%" alt="Settings"></p>

## What works where

| Mode | Controls | Requirement |
| --- | --- | --- |
| Music website | Search, switch providers, supported player actions | Sign-in, full tracks and seeking depend on the site, account and browser. |
| Local Studio | Repeat, ten-second jumps, EQ, lyrics offset and DJ scenes | Select your own files. EQ depends on the device. Visuals follow playback time. |
| Sync Room | One host coordinates up to four guests | Same Wi-Fi and matching local tracks in the same order. Sync is approximate. |
| TV link | Launch, search, dim, return Home and supported playback commands | Sound must be in front on the TV. Two-device verification is pending. |

Sound profiles are local. Websites manage their own accounts. Profiles share website sessions, so sign out of each provider before sharing a device. Voice activation is experimental.

## Build on Windows

Use JDK 21, Android SDK platform 36, Build Tools 36.0.0 and the included Gradle 8.13 wrapper. Set `ANDROID_HOME` to the SDK directory. The first build may download dependencies.

```powershell
.\gradlew.bat :app:assembleDebug --max-workers=2
```

Find the debug build at `app/build/outputs/apk/debug/app-debug.apk`. Use a separate test device if an installed release has a different signing key. Keep signing credentials outside the repository.

[Studio 14 checklist](docs/STUDIO14.md) · [Benchmarks](benchmarks/README.md) · [Vision](docs/PROJECT_VISION.md) · [Roadmap](docs/ROADMAP.md)

<details>
<summary>Earlier development milestones</summary>

[Glass 56](docs/GLASS56.md) · [RC1 architecture](docs/ARCHITECTURE.md) · [RC1 tests](docs/RC1-TESTS.md) · [RC1 notes](docs/RC1-NOTES.md)

</details>
