# Sound RC8 • experimental hands-free mode

Use Run.ps1 from the RC7 project root with -Phone and the target serial number. Keep the existing release key private. The update checks source hashes, backs up changed files on D, builds and signs locally. No automatic uninstall or publication.

## First use

Pause music. Hold the Home mic or the top-right sound. button in the built-in browser. Choose Set up and grant microphone permission while using the app. Say Hey Sound once at each of three prompts, in a quiet room. Leave a pause after the phrase. Wait for Listening before speaking one command. Try headphones when music is playing.

Enabled only on supported Android 12+ devices with local speech recognition and an installed language model. The recognizer uses the device language. When the app loses focus, including when dialogs open, wake detection pauses. It works on the unlocked Sound home screen and recognized built-in player pages. No background service, locked-screen listening or external-tab control. The manual mic uses the system speech provider and may require internet.

This is a small speaker-trained detector, not authentication. It can miss or mishear words, especially during playback. It consumes battery and may interrupt audio. Similar sounds can trigger commands. Three microphone patterns are stored in private app preferences on the device. Hold the same button to turn off or Forget voice. Sound does not save raw wake audio. Avoid speaking sensitive information.

## Quick tests

- Say Hey Sound, pause, then queue Alpha then Beta. Look for two entries without Apply. Also try pehle Alpha phir Beta.
- Say open queue. Check the order. Manual edits apply immediately. Undo before closing. Finish session still requires consent to save a playlist. The queue contains temporary searches, with no automatic Spotify sequencing.
- Try volume down, timer 15, cancel timer and stop listening. In the browser try dim screen. Search and platform changes may interrupt playback.
- Lock the screen, switch apps and test Turn off. Verify wake detection stops. Test on a physical phone before distributing. Check TV focus separately.
