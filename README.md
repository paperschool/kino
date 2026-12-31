# Kino

A very small Android TV player for [Stremio](https://www.stremio.com/) addons, built for one slow projector: the **Anker Nebula Capsule 3**.

The full Stremio app struggles on that hardware. Kino speaks the same addon protocol but uses plain Android views, hardware video decoding and very little memory. Everything runs on the projector: no computer, server or account needed.

> **A personal, educational project.** It exists to learn how addon protocols, torrent streaming and Android TV work on weak hardware. It isn't affiliated with Stremio, Anker, IMDb or Letterboxd, and comes with no support or warranty.

## What it does

- **Home:** continue watching, wildcard picks, popular, top rated
- **Film and TV:** rows from your addons, plus one per genre
- **Search and history**, with resume
- **Streams** sorted by quality, seeds or size. Files that can't fit in free storage are hidden.
- **Subtitles** from addons or inside the video, switchable during playback
- **Scrubbing** that starts at 5 seconds and speeds up as you hold

It ships with two addons: Cinemeta (catalogue) and OpenSubtitles v3 (subtitles). A few list addons (IMDb Top 250, Letterboxd, streaming services) are offered under **Settings → Addons and lists**. **No addon that provides video is included.** You add your own by URL.

## Before you use it

- **Only play what you have the right to watch.** Public-domain films are good for testing.
- **Torrents are peer to peer.** Other peers can see your IP address, and Kino uploads (up to 100 KB/s) while a torrent plays. It has no VPN or proxy.
- **Addons are third-party services.** They see what you look up, and many are run by volunteers and may disappear.
- **Plain HTTP is allowed**, because many addons and trackers need it.

## Compatibility

| | |
|---|---|
| Built for | Nebula Capsule 3 (model D2425): Android 14, 32-bit ARM, 4 cores, 2 GB RAM |
| Should run on | Android 9 or later, `armeabi-v7a` or `arm64-v8a`; only the Capsule 3 and an emulator have been tried |
| Video | whatever the device decodes in hardware (H.264, HEVC, AV1 and VP9 on the Capsule 3) |
| Audio | device decoders, then FFmpeg for AC3, E-AC3 and DTS |

Measured on the projector: opens in about 0.5 s, starts a well-seeded torrent in about 14 s, uses about 60 MB browsing and 117 MB playing 1080p H.264. Playback longer than a few minutes hasn't been formally tested yet.

## Install

1. On the projector, open Settings → System → About and press **Build** seven times. Then turn on USB/network debugging in Developer options.
2. Download the APK from [Releases](https://github.com/paperschool/kino/releases).
3. From a computer with [adb](https://developer.android.com/tools/adb) on the same network:

```sh
adb connect <projector-ip>:5555
adb install -r kino-v1.0.0.apk
```

To avoid typing a long addon URL with the remote, send it from the computer, then press **Add** on the projector:

```sh
adb shell "am start -n app.kino/.AddonsActivity --es url 'https://example.com/manifest.json'"
```

## How it works

```mermaid
flowchart LR
    subgraph Kino["Kino (one app, on the projector)"]
        UI["Screens<br/>Main · Detail · Addons"]
        Rows["Rows<br/>what each tab shows"]
        Addons["Addons<br/>protocol client"]
        Player["PlayerActivity<br/>Media3 ExoPlayer"]
        Torrent["Torrent<br/>libtorrent"]
        Store[("Settings · History<br/>SharedPreferences")]
        Disk[("Temporary video file")]
    end
    UI --> Rows --> Addons
    UI --> Player
    UI --> Store
    Player --> Store
    Player --> Torrent --> Disk
    Addons <-->|"HTTP + JSON"| Remote["Stremio addons"]
    Torrent <-->|"BitTorrent"| Peers["Peers and trackers"]
    Player <-->|"HTTP"| Direct["Direct links, subtitle files"]
```

### Playing a torrent

There's no local web server. ExoPlayer reads the partly downloaded file through a custom `DataSource`, which waits until the piece it needs has arrived.

```mermaid
sequenceDiagram
    actor You
    participant D as DetailActivity
    participant A as Addons
    participant P as PlayerActivity
    participant T as Torrent
    You->>D: Pick a title
    D->>A: streams(type, id)
    A-->>D: Playable streams, sorted
    You->>P: Pick a stream
    P->>T: prepare()
    T->>T: Find peers, fetch file details
    loop While playing
        P->>T: await(position)
        T->>T: Prioritise the pieces just ahead
        T-->>P: Bytes ready to read
    end
    You->>P: Leave the player
    P->>T: close(), delete the video
```

### Main types

```mermaid
classDiagram
    class Addon {
        catalogs
        supports(resource, type, id)
        catalog() meta() streams() subtitles()
    }
    class Catalog {
        type, id, name
        genres
    }
    class Item {
        id, type, name
        poster, rating, progress
    }
    class Row {
        title
        items
        loader
    }
    class Torrent {
        prepare() seek() await() close()
    }
    class TorrentDataSource {
        open() read() close()
    }
    Addon "1" *-- "many" Catalog
    Row o-- "many" Item
    Row ..> Addon : loads from
    TorrentDataSource --> Torrent : reads through
```

### Where things are

Everything is in [`app/src/main/java/app/kino`](app/src/main/java/app/kino).

| File | Job |
|---|---|
| `Addons.kt` | Addon protocol, parsing, stream filtering and sorting |
| `Rows.kt` | Which rows each tab shows |
| `MainActivity.kt` | Top bar, tabs, poster rows, settings |
| `DetailActivity.kt` | Film/show page, episodes, stream list |
| `PlayerActivity.kt` | Playback, subtitles, scrubbing |
| `Torrent.kt` | Torrent session, piece priorities, ExoPlayer data source |
| `AddonsActivity.kt` | Add and remove addons |
| `Settings.kt`, `History.kt` | Saved preferences and progress |
| `Ui.kt` | Shared view helpers and image loading |

### Design rules

- Plain views. No Compose, WebView or animations.
- Rows load only when they're about to be seen.
- The torrent engine runs only while the player is open, and the video is deleted on exit.
- The whole file must fit in free storage, because it's written to disk as it plays.

Findings and open questions are in [NOTES.md](NOTES.md).

## Build

Needs JDK 17 and the Android SDK (platform 36).

```sh
./gradlew testDebugUnitTest assembleRelease
```

The APK is written to `app/build/outputs/apk/release/`. Use the release build on real hardware, as debug is slower. Local builds are signed with your debug key, so uninstall a released version before installing your own.

### Releases

GitHub Actions tests and builds every push to `main`. Pushing a tag that matches `versionName` (such as `v1.0.0`) also publishes a signed APK. Raise `versionCode` each time. It needs two repository secrets: `KEYSTORE_BASE64` and `KEYSTORE_PASSWORD` (key alias `kino`).

## Licence

[GPL-3.0](LICENSE), required by the bundled [Jellyfin FFmpeg decoder](https://github.com/jellyfin/jellyfin-androidx-media). Also built on [Media3](https://github.com/androidx/media) (Apache 2.0) and [libtorrent4j](https://github.com/aldenml/libtorrent4j) (MIT).
