# Architecture

How Kino works inside, and how to build it. For setup, see [Installation](installation.md).

## Overview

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
    P->>T: close(), save progress and keep the video
```

### Channels

There is no broadcast and no server: each device works out the same guide by itself.

- **Pool:** each channel draws on up to a few hundred rated titles from the catalogue addon. It's fetched once a day and kept on disk. Most channels are a genre or a mix of them, Christmas is a title search, decades keep the 150 best-known films of their years, and moods with no genre, such as Cyberpunk, are hand-picked lists in `Picks.kt`.
- **Schedule:** the day starts at 04:00 UTC and is filled back to back using each title's listed length. Every slot goes to the title with the lowest hash of seed, channel, day and slot, so a title joining or leaving the pool changes few slots. Each title gets one day in a cycle as long as the pool allows, and a film in several genres belongs to one of their channels at a time, so repeats are rare.
- **Tuning in:** the player picks a well-seeded stream and starts at the current time minus the programme's start. A stream that fails, has no peers after 25 seconds, or isn't expected to start within a minute is replaced by the next best, then by the next programme.

Listed lengths are approximate, so programmes can start a little early or late. Two devices match only if they have the same seed and got the same catalogue that day. Channels aren't saved to history.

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

Everything is in [`app/src/main/java/app/kino`](../app/src/main/java/app/kino).

| File | Job |
|---|---|
| `Addons.kt` | Addon protocol, parsing, stream filtering and sorting |
| `Rows.kt` | Which rows each tab shows |
| `Channels.kt` | Channel list, daily schedule, stream choice for channels |
| `Picks.kt` | Titles for the hand-picked channels |
| `Banner.kt` | What's on, along the bottom of the player |
| `LoadingView.kt` | The loading screen for films and episodes |
| `SubtitleLook.kt` | Subtitle size and style |
| `Guide.kt`, `VhsView.kt` | The guide with its preview pane, and the tape effect while tuning |
| `EffectsView.kt` | Old TV effects laid over a playing channel |
| `MainActivity.kt` | Top bar, tabs, poster rows, settings |
| `DetailActivity.kt` | Film/show page, episodes, stream list |
| `PlayerActivity.kt` | Playback, subtitles, scrubbing |
| `Torrent.kt` | Torrent session, piece priorities, ExoPlayer data source |
| `AddonsActivity.kt` | Add and remove addons |
| `Settings.kt`, `History.kt` | Saved preferences and progress |
| `Updates.kt` | Finds and installs new releases |
| `Panel.kt`, `SplashView.kt` | Side menus, and the opening splash |
| `Ui.kt` | Shared view helpers and image loading |

### Design rules

- Plain views. No Compose, WebView or animations.
- Rows load only when they're about to be seen.
- The torrent engine runs only while the player is open, and only the last video is kept, for up to three days.
- The whole file must fit in free storage, because it's written to disk as it plays.

Findings and open questions are in [NOTES.md](../NOTES.md).

## Build

Needs JDK 17 and the Android SDK (platform 36).

```sh
./gradlew testDebugUnitTest assembleRelease
```

The APK is written to `app/build/outputs/apk/release/`. Use the release build on real hardware, as debug is slower. Local builds are signed with your debug key, so uninstall a released version before installing your own.

### Releases

GitHub Actions tests and builds every push to `main`. Pushing a version tag also publishes a signed APK. For each release:

1. Raise `versionCode` and `versionName` in `app/build.gradle.kts`.
2. Add a section for the version to [CHANGELOG.md](../CHANGELOG.md). It becomes the release notes, and the release fails without it.
3. Commit, then push a tag that matches `versionName`, such as `v1.1.0`.

Installed copies find the new release through GitHub's latest-release link (`Updates.kt`), which relies on the APK being named `kino-<tag>.apk`.

 It needs two repository secrets: `KEYSTORE_BASE64` and `KEYSTORE_PASSWORD` (key alias `kino`).
