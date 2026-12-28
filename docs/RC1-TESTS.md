# RC1 verification record

## Evidence from the OnePlus Nord CE 3 Lite

| Measurement | Result |
| --- | --- |
| Installed debug APK | 3,124,144 bytes |
| Signed release candidate on disk | 2,554,290 bytes (2.44 MiB) |
| Signature verification | apksigner reported Verifies with v1, v2 and v3 |
| Three final cold starts | 940, 839 and 808 ms. Median 839 ms. |
| UI checks | All 10 passed across runs. USB connectivity interrupted the first run. |
| CI evidence | [Glass 56 run at 2d9e7c7](https://github.com/tanishq980/multimedia-browser/actions/runs/52300304374). RC1 CI status is separate. |

The digital signature was verified on the laptop. All phone UI results below are from the debug APK.

| Script | Observed pass condition |
| --- | --- |
| check-hub | Picker opened and closed |
| check-more | Settings opened and closed |
| check-queue | Cancel preserved queue count |
| check-library | Save cancelled and library opened |
| check-controls | Timer, themes and typed two-item draft |
| check-screen | Pairing menu cancelled on retry |
| check-music | Local controls and fullscreen toggle |
| check-room | Room menu and three-item Hinglish text draft on rerun |
| check-night | Night settings opened and closed on rerun |
| check-glass | Dock shortcuts opened Queue and local player on rerun |

## Signed candidate acceptance checklist

Record pass, fail or blocked with the model, OS, app version, browser mode and observed behavior. Do not record account details or QR codes.

- [ ] Fresh install on a phone or TV without a conflicting debug installation. Verify the launcher and Guest entry.
- [ ] On each service, verify official login, full track where authorized, switch without overlapping audio and revisit after restart. Record locked-screen behavior separately.
- [ ] Play a local file. Save an EQ adjustment, reopen it, load a matching LRC file and try DJ Night.
- [ ] Try the one-minute Night timer. Verify fade, dim, final stop and brightness restoration. Repeat with cancellation.
- [ ] Verify the microphone recognizer separately from typed commands.
- [ ] On the Croma Google TV, verify remote-only navigation through setup, service picker, player, Settings and Back.
- [ ] On the same Wi-Fi, pair phone and TV. Confirm both supported service searches arrive, then disconnect.
- [ ] Join a local room with a second device. Try pause, seek, next and disconnect. Repeat with four guests before claiming capacity.
- [ ] Verify the built-in cache cleanup and record which sessions persist.

A failed test should include the steps, expected result, actual result and whether it repeats. No production compatibility claim is implied.
