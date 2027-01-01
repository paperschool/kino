# Changelog

Each release's notes on GitHub are copied from its section here.

## 1.7.1

The same app as 1.7.0 with a new version number, so that devices running a test build of 1.7.0 are offered the finished one.

## 1.7.0

### Added
- **TV banner on channels:** press OK for the channel, what's on, how long is left and what's next, with every control in one row below: Back on the left, play in the middle, the rest on the right. Films and episodes get the same bar, with when they end.
- **Subtitle look:** four sizes, and no background, a drop shadow or a highlight. In the subtitle menu and in Settings.
- **Resume without reloading:** the last torrent you played stays on disk (up to three days, or until another one starts), so going back to it is almost instant. It's marked **ON DISK** in the stream list.
- **Pick a stream while it loads:** press OK on the tuning or loading screen for the full stream list.
- **Audio button** in the player: switch between the languages in a video, or jump to another stream that seems to have yours, at the same point. Your pick carries over to the next video, and Kino favours streams that have it. Also in Settings.
- **Speed button**, in place of the cog.
- Icons for the player buttons, named as you highlight them.

### Changed
- Menus slide in from the side, in the same style as the rest of the app, with the current choice highlighted.
- A short Kino splash while Home loads.
- New loading screen for films and episodes, in the middle of the screen.
- **More variety on channels:** genre channels draw on far more titles, a film stays on one genre channel at a time, and nothing repeats until the channel has been through its list.
- **Smarter stream choice:** big files are fine when they have the seeds for it. Kino now estimates how long a slow stream needs and only switches if it isn't getting anywhere.
- Up and Down no longer change channel.
- Back goes up one level at a time: from the page to its tab, then Home, then out.

### Fixed
- **Loading got stuck at 70%:** Kino lost nearly everyone it was downloading from just before jumping to where you were watching, and then often gave up on the stream.
- Less waste while a stream starts, and up to 256MB loaded ahead (was 64MB) to ride out slow patches.
- Player buttons line up.
- Subtitles move up out of the way of the player bar.

## 1.6.0

### Added
- **Four new film channels:** Dystopia, Feel Good, Ghibli and the 2020s. The 2020s skips films from the last four months, as those are often only out as cinema recordings.
- **Effects button** in the player on channels: switches the old TV effects off or back on without leaving the channel.

## 1.5.0

### Added
- **13 new channels:** Rom-Com, Whodunnit, Heist, Kung Fu, Cyberpunk, Period, Bad Movies, the 70s, 80s, 90s, 2000s and 2010s, and Saturday AM cartoons on the TV side.
- **Old TV effects on channels:** a roll of tape noise now and then, RGB pixels and noise over the picture. Turn each one off in **Settings → Channel postprocessing**. Films and episodes you pick yourself are never touched.

### Fixed
- The tuning static could speed up the longer a channel took to tune in.

## 1.4.0

### Added
- **Simple mode** in Settings: no stream list. Press Play on a film or pick an episode, and Kino finds the best stream. If one fails it tries the next, and only asks you to choose if none of them play.

## 1.3.1

### Changed
- The guide is a timeline again, with blocks as long as the programmes. Looking ahead slides it along, for as far as the day goes.

## 1.3.0

### Added
- The guide shows the next three programmes on every channel. Left and Right look ahead.
- A preview beside the guide with a still, length and description.

## 1.2.1

### Added
- A still of the film or episode while a channel tunes in, and a note that a wait is normal.

### Changed
- Channels say when they switch to another stream, and why.
- The tuning effect has finer grain and is calmer.

### Fixed
- Typing a channel seed replaces the old one.
- Up from the first channel reaches the Film and TV switch.

## 1.2.0

### Added
- **Channels:** a TV guide of made-up film and TV channels, from Action to Cozy and Christmas. Pick one and join whatever is on, part-way through. The next programme follows by itself, and Up and Down change channel.
- **Channel seed** in Settings. Devices with the same seed show the same guide.
- Loading screens show a percentage that follows real progress.

## 1.1.1

### Fixed
- Smoother scrolling: muted posters no longer slow it down.
- Update checks no longer fail when GitHub's hourly limit is reached.

## 1.1.0

### Added
- **Lists on Home:** choose which IMDb, Letterboxd and streaming lists appear as rows on Home.
- **Updates:** Kino checks GitHub for new releases when it opens, and can install them from Settings.
- The version and commit are shown in Settings.

### Changed
- Posters are slightly muted until selected.

If you're on 1.0.0, install this version by hand. Later ones can be installed from Settings.

## 1.0.0

First release.

- Browse, search and play from Stremio addons, with history and resume
- Torrent and direct streams, sorted by quality, seeds or size
- Subtitles in many languages, switchable during playback
- Scrubbing that starts fine and speeds up
