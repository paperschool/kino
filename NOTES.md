# Kino

Standalone Stremio-addon player for the Anker Capsule 3. One APK, no Mac or server needed.

## Goals
- [ ] **Profile on the projector** (deferred). Compare idle / Stremio browsing / Stremio playing / Kino playing:
      CPU per thread, RAM + swap + app kills, slow frames, decoder used, dropped frames, temperature, Wi-Fi, storage.
      Results may change the design.
- [ ] **Go/no-go:** 20 min of torrented 1080p with no dropped-frame bursts or memory kills.
      If it fails: debrid is the fallback (direct links already play, with no torrent engine).

## Design rules
- Plain Views. No Compose, WebView or animations.
- Torrent engine only runs while the player is open. The last video stays on disk for a quick return; one at most.
- Whole file must fit in free storage.
- Rows load only when about to be seen (Film/TV have 20+ each).
- Look: Gunmetal Sakura Dark palette. Sakura fill for focused buttons/posters; raised strip + edge bar for lists. Colours live in `res/values/styles.xml`.

## Findings
- libtorrent 2.1.0-39 ignores its sequential flag here, so `Torrent.kt` sets piece priorities itself
  (nearest 1MB, then 8MB, 24MB, 256MB).
- Slow starts came from peers spreading over too wide a top tier, and from single slow peers holding the next piece.
  Projector, 4 alternating runs each, same film: 22.3s before, 14.0s after (worst 39s -> 15s). MP4s also need their
  index read first (about 4MB for the test film), then a second jump when resuming.
- The Capsule 3 runs Android 14 with a 32-bit system. Its load average sits near 60 because vendor driver threads
  wait in D state; the CPU is mostly idle.
- Projector: hardware H.264, ~0 dropped frames in the first minute, a third of one core, 117MB.
- Scrolling: 2-3% late frames. Compiling ahead of time (`cmd package compile -m speed`) made no difference.
- A colour filter on every poster made the slowest 10% of frames ~37ms instead of ~26ms, so the muted copy is made once at load.
- Still untested: 20+ minute sessions, subtitle tracks inside the video.

- Cinemeta's "Featured" is not sorted by score, so "Top rated" ranks ~200 popular titles by IMDb rating.
- IMDb/Letterboxd/streaming lists come from volunteer-run addons (`Addons.SUGGESTED`) and may disappear.

## Useful commands
    ./gradlew assembleRelease   # use release: the debug build is slower
    adb connect <projector-ip>:5555
    adb install -r app/build/outputs/apk/release/app-release.apk
    adb logcat -s Kino        # playback stats every 10s
    adb shell "am start -S -n app.kino/.AddonsActivity --es url 'https://.../manifest.json'"   # prefill addon URL
