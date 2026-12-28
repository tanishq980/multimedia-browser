# sound. 1.0.0-rc1 | Android pre-release

This candidate is for testing on Android phones and TV. The signed APK is 2,554,290 bytes. Use the attached APK, not a debug build from CI.

## Changes since Glass 56

- Added separate play and pause key handling for local playback and suppressed repeated media-key events.
- Added a connection-error message with a reload shortcut on TV.
- Made the DJ Night command turn on the visualizer and added a Night Mode shortcut.
- Adjusted player cleanup on playback errors and added a retry for interrupted UI checks.

## Test priorities

Please check TV navigation with a remote, provider sign-in and playback, the one-minute Night timer, and same-network pairing. Report the device model, Android version and steps to reproduce a problem. Never include passwords or pairing codes.

## Limits

The phone debug build passed ten UI checks across runs. Signed-device testing is pending. Some providers may require their own app or subscription. Local rooms require matching local files. TV control covers supported navigation and search. A release-signed APK cannot replace a debug build signed with a different key. Use a fresh test device if you need to keep existing local data.
