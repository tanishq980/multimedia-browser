# Sound 1.0.0-rc3

This candidate uses a single embedded player per browser activity. Re-selecting the same recognized platform with no query keeps the current page when navigation is settled. Switching services loads a new page. Song position is not saved. Cookie writes are requested on pause and navigation. Providers control sign-in duration.

## Phone checks pending
- Open an embedded provider. Navigate inside it and select the same service. Check the current page stays open.
- Switch between two providers. Check each login after reopening Sound. Test full playback independently with an eligible account. Browser tabs have a separate session.
- Disable connectivity and request an uncached page. For a main-frame connection error check retry after reconnecting. Retry uses the last app search or service home. The one-time tab opens the service home.
- Check recent order, clear history and disable recents. The selected service is retained.
- More > Browser preferences offers automatic, Lite and Standard effects. Check the mic, recovery fade and local visualizer. An explicit visualizer override takes priority until the performance setting is changed.
- Daily resource cache cleanup is opt-in and runs on browser exit at most once per 24 hours under normal clock conditions. Check logins and playlists afterwards.
- Test TV focus, actual pairing, room sync and playback separately. Offline logic checks do not exercise Android.
