# Quick voice • RC9 experimental

Install over the RC8 source tree. Run the update script from the project root. The build signs with the existing local key and checks the APK budget. No uploads or automatic uninstalls.

On Android 13+ connect a wired headset, hold Home mic and choose Quick voice. The input notice reports the actual AudioRecord route. With a phone mic notice speak near the phone. A headset without a microphone will not provide input. Check the last input and speech status by holding the mic again. Select Turn off to stop or Classic for the older separate wake step.

Sound records short speech segments while enabled and focused on Home, built-in browser or local player. This includes nearby speech. Clips are handed to the on-device recognizer through a memory pipe. Sound writes no audio files. This can consume battery and mishear a phrase. Some devices ignore supplied audio or lack speech models. Three failed recognitions pause the mode. No background or locked-screen listening.

Choose a local track first. Say “Hey Sound, stop the song” without pausing. It should pause without resetting the position. Repeat to ensure it stays paused. Say “Hey Sound, play the song” to resume. Check host-only control in a room. Then try a track already open in the built-in player. Web commands require a controllable Spotify player or media element on Spotify or Apple Music. They cannot start an arbitrary song or bypass account restrictions. Check the result on the actual device.

The local player accepts playback, volume and stop listening. On Home or a supported built-in page try “Hey Sound, queue Alpha then Beta”. Temporary entries are searches. Permanent saving still requires confirmation. Run node checks/web-voice.cjs from the project root for optional simulated player tests.
