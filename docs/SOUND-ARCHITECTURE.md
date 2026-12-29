# Sound Studio architecture

[Overview](../README.md) · [Validation](VALIDATION-RC14.md)

The Android shell routes a listening session to a website or the local player. This separation determines which controls Sound can offer.

```mermaid
flowchart TD
    H["MainActivity · Home"] --> B["BrowserActivity"]
    H --> L["LocalMusicActivity"]
    H --> Q["QueueEditor and MoodLibrary"]
    B --> W["Android WebView"]
    B --> C["Custom Tab"]
    W --> P["Provider website"]
    C --> P
    W --> D["SoundDock and TrackTools"]
    D -->|Search terms| Q
    L --> M["MediaPlayer"]
    M --> E["Device EQ and timed lyrics"]
    L --> R["ListeningRoom"]
    R -->|Timing and commands| G["Guest devices with local files"]
    H --> T["ScreenLink"]
    T -->|Supported actions| V["Paired TV"]
    classDef surface fill:#102a35,color:#f8fafc,stroke:#5eead4
    classDef external fill:#32263b,color:#fff7ed,stroke:#f5bb80
    class H,B,L,Q,D,R,T surface
    class P,G,V,C external
```

## Following a track

**Web playback.** BrowserActivity loads the provider. The built-in dock depends on the player controls exposed by the page. A visible page does not establish that seeking or playback works. A Custom Tab hands the page to a browser with its own session. Search terms can travel between providers. Playback position and provider credentials stay with the original service.

**Local playback.** MediaPlayer supplies the clock for lyrics and visual scenes. Studio can shift timed lyrics by up to five seconds, apply a supported EQ preset and run a 1–180 minute Night timer. A new player session requires selecting the lyrics file again.

**Shared listening.** The host and guests open matching local tracks in the same order. Timing commands coordinate independent players without sending the audio files. The TV link carries a separate set of navigation and player actions. It requires a foreground receiver and does not mirror the phone display.

## Storage and privacy

The APK uses the device WebView. Its download size excludes evolving website cache, local app data and system components. Browser storage controls and provider sign-out serve different purposes. Check both on a shared device. Keep account details, pairing codes, signing keys and raw device dumps out of issue reports.
