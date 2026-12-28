# sound. | Glass 56 beta

An Android phone and TV browser for switching between music services, plus a separate player for local files. Kotlin, Android XML, WebView and browser tabs. No account server.

## Use it

- Tap the service name to choose a platform. In the built-in player, hold the service name to return to the previous service. Options also lists the previous service. This opens its main page. Position and track are not restored.
- Use Login mode to select a browser tab for services with sign-in problems. Sessions can expire and browser tabs have separate cookies. Sign out of each provider on shared devices.
- Hold Home in the dock to see storage. Clearing the built-in web cache is manual. The displayed folder size includes other cached data.
- Choose the middle music note to open local files. Night mode remembers dim and fade levels. DJ Night is a playback-clock animation. Sync Room requires matching audio files in order on the same Wi-Fi, with up to four guests. Service audio is not redistributed.
- The optional local profile is a convenience lock. It does not encrypt provider data or create an online identity.

## Reproduce the build

Use JDK 21, Android SDK 36, the checked-in Gradle wrapper and one authorized test phone. Keep local.properties and keys out of Git.

```powershell
.\gradlew.bat :app:assembleDebug --max-workers=2
powershell -NoProfile -ExecutionPolicy Bypass -File .\scripts\sound-test.ps1 -Install
```

Under 50,000,000 bytes is the APK limit. The debug APK and installed storage are separate measurements. The public-repository workflow builds a debug artifact and checksum for three days. It skips private repositories. CI does not run hardware checks. CI debug keys can differ across builds. Use the same local signing key for device updates.

## Evidence

Glass 55 at 07fc0c2 on OnePlus Nord CE 3 Lite passed 10 UI checks. The phone build measured 3,467,136 bytes and one cold launch took 896 ms. Glass 56 needs a new result.

## TV checklist

Use a trusted tester and the same local APK. For a shared TV use guest mode and avoid personal passwords. Record TV model, OS, WebView version and any failed step.

- [ ] TV launcher shows the sound. banner. A remote alone can reach guest mode.
- [ ] From provider, Left reaches Pair phone, Down reaches Open, Right returns to provider.
- [ ] From provider, Down reaches search, moods, queue and dock. All five dock controls respond.
- [ ] Open a website. Test toolbar arrows, Down into page, Back, MENU if available and switching.
- [ ] Use one shared Wi-Fi network. TV shows QR. Phone scans it. Try Spotify and Apple Music search and disconnect.
- [ ] Check local audio, 1-minute Night timer and restore, then Sync Room with the same files on both devices.
- [ ] Confirm service playback and session retention separately. Record limitations and log out.

Do not publish debug builds as production releases. Keep the release key and any passwords outside the repository.
