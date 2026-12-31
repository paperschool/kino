<p align="center"><img src="docs/logo.svg" alt="Kino" width="360"></p>

# Kino

**A small, fast Android TV player for [Stremio](https://www.stremio.com/) addons, made for the Anker Nebula Capsule 3.**

The full Stremio app struggles on a small projector. Kino uses the same addons in a much lighter app. Everything runs on the projector, with no computer, server or account needed.

> A personal, educational project, not affiliated with Stremio or Anker. Please read [Legal and safety](docs/legal-and-safety.md) before using it.

## Features

- **Home:** continue watching, wildcard picks, popular and top rated
- **Film and TV:** rows from your addons, plus one for each genre
- **Channels:** a TV guide that is always on. Pick a channel and get what you get.
- **Search and history**, with resume
- **Streams** sorted by quality, seeds or size, or picked for you in simple mode
- **Subtitles** in many languages, switchable while you watch
- **Scrubbing** that starts fine and speeds up as you hold
- **Lists** from IMDb, Letterboxd and streaming services. Pick which ones appear on Home.

## Get started

1. Download the APK from [Releases](https://github.com/paperschool/kino/releases).
2. [Install it on your projector](docs/installation.md#install-kino).
3. [Add your addons](docs/installation.md#add-addons). None that provide video are included.

## Compatibility

Built for and tested on the **Nebula Capsule 3** (model D2425, Android 14). It should also run on other Android TV devices with Android 9 or later and an ARM processor, but those haven't been tried.

| On the Capsule 3 | |
|---|---|
| Opens in | about 0.5 s |
| Starts a well-seeded torrent in | about 14 s |
| Memory | 60 to 110 MB browsing, about 120 MB playing 1080p |
| Video | H.264, HEVC, AV1 and VP9 decoders in hardware (only H.264 tested so far) |
| Audio | includes AC3, E-AC3 and DTS |

Long viewing sessions haven't been formally tested yet.

## Documentation

- [Installation](docs/installation.md): install Kino, add addons, fix common problems
- [Architecture](docs/architecture.md): how it works, diagrams, building and releasing
- [Legal and safety](docs/legal-and-safety.md): torrents, privacy and disclaimers

## Licence

[GPL-3.0](LICENSE), required by the bundled [Jellyfin FFmpeg decoder](https://github.com/jellyfin/jellyfin-androidx-media). Also built on [Media3](https://github.com/androidx/media) (Apache 2.0) and [libtorrent4j](https://github.com/aldenml/libtorrent4j) (MIT).
