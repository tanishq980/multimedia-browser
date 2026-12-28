<p align="center"><img src="app/src/main/res/drawable-xhdpi/sound_tv.png" width="320" alt="sound."></p>

# sound. · Music browser for Android phones and TV

Open a music service, search for a track and switch back to the previous service from one toolbar. For music you own, the local player adds a per-track equalizer, timed lyrics and private listening rooms over Wi-Fi.

**1.0.0-rc1** · Signed APK **2.44 MiB** · **10/10** phone UI checks passed across runs on the debug build · TV verification pending

[Architecture](docs/ARCHITECTURE.md) · [Test results](docs/RC1-TESTS.md) · [Release notes](docs/RC1-NOTES.md) · [GitHub Actions](https://github.com/tanishq980/multimedia-browser/actions)

<p align="center"><img src="docs/screens-rc1/home.png" width="23%" alt="sound. home"> <img src="docs/screens-rc1/player.png" width="23%" alt="sound. player"> <img src="docs/screens-rc1/night.png" width="23%" alt="sound. night"> <img src="docs/screens-rc1/settings.png" width="23%" alt="sound. settings"></p>

## Choose how to listen

| Goal | Where to start | What to expect |
| --- | --- | --- |
| Browse music | Tap the service name on Home | Open an official website in WebView or use a browser tab through Login mode. |
| Switch services | Hold the service name in the built-in player | Return to the previous service’s start page. Playback position is not transferred. |
| Plan a session | Queue or Settings → Commands | Try “pehle Alpha phir Beta”. Edit the draft, then choose Finish session to save the searches by mood or discard them. |
| Play local tracks | Music note → Open | Select audio files. Try EQ, an LRC file, DJ Night or a sleep timer with dimming and volume fade. |
| Listen together | Local player → Room | One host and up to four guests use the same files in order on the same Wi-Fi. Only playback state travels between devices. |
| Link a TV | Connect TV | Pair by QR for Spotify and Apple Music navigation and search. Both devices need the same network. |

The picker lists Spotify, Apple Music, YouTube Music, SoundCloud, Bandcamp, Deezer, Mixcloud, YouTube and JioSaavn. You can add a trusted site. Sign-in, playback, subscriptions and available features depend on each provider and device. A listing does not certify compatibility.

## Build on Windows

Use JDK 21, Android SDK platform 36, Build Tools 36.0.0 and Platform Tools. Set ANDROID_HOME to your SDK folder. The repository includes the Gradle wrapper.

```powershell
.\gradlew.bat :app:assembleDebug --max-workers=2
powershell -NoProfile -ExecutionPolicy Bypass -File .\scripts\sound-test.ps1 -Install
```

Connect one unlocked phone for the second command. Finish setup and press Enter on Home. Tests restart the app, so save drafts first. The debug APK is in `app/build/outputs/apk/debug/`.

## Storage and privacy

- The APK budget is under 50,000,000 bytes. Installed data, cache and RAM are separate measurements. Hold Home in the dock to inspect storage.
- Choose Guest or set up a single local profile on Android 8 or later. The profile does not verify email, encrypt all app data or sync across devices.
- Music sites manage their own login sessions. Locking the profile leaves website sessions intact. Sign out of providers on shared devices.
- GitHub Actions builds a debug APK on eligible public-repository pushes. Release signing stays on the developer’s machine. Keep the signing key and password out of Git.

## Project history

[Original vision](docs/PROJECT_VISION.md) · [Roadmap](docs/ROADMAP.md) · [Glass 56 baseline](docs/GLASS56.md) · [Benchmarks](benchmarks/README.md)
