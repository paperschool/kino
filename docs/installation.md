# Installation

Kino isn't in the Play Store, so you install the APK yourself. These steps are for the Nebula Capsule 3; other Android TV devices are similar.

## Install Kino

### Option 1: from a computer

You need [adb](https://developer.android.com/tools/adb), and both devices on the same network.

1. On the projector, open **Settings → System → About** and press **Build** seven times to unlock Developer options.
2. In **Developer options**, turn on USB/network debugging.
3. Find the projector's IP address in its network settings.
4. Download the APK from [Releases](https://github.com/paperschool/kino/releases), then run:

```sh
adb connect <projector-ip>:5555
adb install -r kino-v1.0.0.apk
```

5. Accept the **Allow debugging?** prompt on the projector. If the first attempt failed while it was showing, run the commands again.

Turn debugging off again when you've finished.

### Option 2: on the projector

1. Install **Downloader** (by AFTVnews) from the Play Store.
2. Enter the APK's full link from the [Releases](https://github.com/paperschool/kino/releases) page.
3. Allow Downloader to install unknown apps when asked, then choose **Install**.

### Updating

From 1.1.0, Kino checks for a new version each time it opens. When there is one, open **Settings** and select **Update to …**, then confirm. The first time, Android may ask you to let Kino install apps.

You can also install the newer APK the same way as before. Either way, your addons and history are kept.

If Android reports a signature mismatch, the installed copy was built locally. Uninstall it first, which also clears its addons and history.

## Add addons

Kino comes with Cinemeta (catalogue) and OpenSubtitles v3 (subtitles). **To play anything, you need to add an addon that provides streams.** Read [Legal and safety](legal-and-safety.md) first.

### With the remote

1. Open **Settings → Addons and lists**.
2. Enter the addon's URL and press **Add**. It usually ends in `/manifest.json`, and `stremio://` links work too.

### From a computer

This saves typing a long URL with the remote. It fills in the URL, then you press **Add** on the projector:

```sh
adb shell "am start -S -n app.kino/.AddonsActivity --es url 'https://example.com/manifest.json'"
```

### Ready-made lists

The same screen offers IMDb Top 250, Letterboxd and streaming-service lists. Select one marked `ADD`. They add rows to browse, not streams.

To put lists on Home, open **Settings → Lists on Home**, tick the ones you want and press **Back**. Kino adds the addon behind them for you. Lists from other addons you install, such as your own [Letterboxd lists](https://letterboxd-stremio.netlify.app/configure), appear there too.

### Remove an addon

Select one marked `ON`, then choose **Remove**.

## Troubleshooting

| Problem | Try |
|---|---|
| `adb` can't connect | Check that debugging is still on and the IP address hasn't changed |
| "No stream addon handles this" | Add an addon that provides streams for that title |
| No streams, or many hidden | Kino hides files too big for free storage and torrents with no seeds. The seeds filter is in **Settings** |
| Don't want to choose streams | Turn on **Simple mode** in **Settings** |
| Slow to start | Choose a stream with more seeds, or a smaller file |
