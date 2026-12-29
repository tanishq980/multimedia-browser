# Sound Studio • RC14 combined update

Extract to a new directory on D outside the repository. With your OnePlus unlocked and authorized, launch Install.cmd. It targets the existing project and personal profile 0, checks source versions and saves changed files to D before updating them. It runs offline Java tests, builds debug and release, checks the APK size, signs using your existing private key and verifies installation and launch. Signing requires the original password. No automatic uninstall, git changes to the index, publication or key transfer. Existing SDK, signing key and Gradle user directory are reused.

If USB drops after signing, run Run.ps1 with -Retry and -Phone 95b502a0 from the project folder. Use the signed APK from D:/Sound/Releases/v1.0.0-rc14 for testing. No intermediate RC13 installation is needed for an RC12 checkout. Voice remains unchanged.

## Manual acceptance

- Open Local Music and select two local audio files. In Studio try repeat one, repeat all, the 10-second jumps and the three playback-clock visuals. The visuals do not analyze the audio signal.
- In EQ preview a preset and save for the current track. The device output must support Android Equalizer. Load your own UTF-8 LRC and adjust its timing in Studio. Earlier values display lines sooner. Lyrics files must be selected again after closing the player.
- Night timer accepts 1–180 minutes. Try one minute. Check local gain fade, app dimming and restore. Website audio cannot use the local EQ or per-track fade.
- Host a Sync Room on the same Wi-Fi using the same local tracks in the same order. Invite up to four guests separately. Guest nicknames last for this session. Try Sync everyone now and disconnect one guest. Sync is approximate. No audio is shared.
- Install this build on both phone and TV before pairing. On the phone open the connected TV menu. Test Spotify and Apple Music launches, dim, restore, play, pause and Home. The TV must have Sound in front and the active built-in website must expose a supported player for transport commands. No screen mirroring or arbitrary remote input.
- Try storage controls and verify provider sign-in separately. No UIs or voice were tested by the offline suite. Treat this as a candidate until device testing passes.
