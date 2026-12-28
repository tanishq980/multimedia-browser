# How sound. works

The app uses Kotlin activities and XML layouts. Phone and TV share the same code. Android selects the layout for portrait, landscape or television.

```mermaid
flowchart TD
    Home[MainActivity] --> Sites[Platforms]
    Home --> Queue[QueueEditor]
    Home --> Local[LocalMusicActivity]
    Sites --> Web[BrowserActivity and WebView]
    Sites --> Tab[Browser Custom Tab]
    Queue --> Saved[MoodLibrary]
    Local --> Audio[MediaPlayer and EQ]
    Local --> Room[ListeningRoom]
    Home --> TV[ScreenLink]
    Room --> Link[LinkSession]
    TV --> Link
```

## Playback boundaries

| Path | Control | State |
| --- | --- | --- |
| Built-in WebView | Service website controls playback. The app provides navigation, switching, dimming and timed close. | WebView cookies and site storage. |
| Browser tab | External browser controls playback and sign-in. | Browser session, which may differ from WebView. |
| Local audio | Android MediaPlayer, local EQ, LRC display and playback-clock visuals. Playback pauses on leaving the activity. | Selected file references for the session and local per-track EQ preferences. |

The temporary queue stores search terms. A user can edit them, open a search and explicitly save the list by mood. It does not automatically advance a provider playlist.

## Two different connections

**Phone to TV.** The TV presents a short-lived QR invitation. The phone scans it on the same network. ScreenLink sends Home, Spotify or Apple Music navigation and optional search text. This is not full screen mirroring.

**Listening room.** Each participant opens matching local tracks in the same order. The host invites guests individually and sends track index, duration, position and play state. Guests adjust their local players. Duration checks cannot prove that two files contain the same recording. Drift and dropouts need testing.

## Build and release

The Gradle wrapper builds debug and unsigned release variants. The public repository workflow packages the debug build and checksum. Local signing uses the Android SDK tools and a private keystore outside the repository. CI success does not verify audio, account access or hardware behavior.
