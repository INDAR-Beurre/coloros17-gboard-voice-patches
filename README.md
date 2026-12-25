<h1 align="center">ColorOS 17 Gboard Patches</h1>

<p align="center">
  One patch that turns Gboard into ColorOS 17's China ROM exclusive Breeno Keyboard,
  with Rambler voice typing and its original light bar animation.
</p>

<p align="center">
  <img src="assets/screenshots/preview.png" alt="ColorOS 17 Gboard Patches Preview" width="100%"/>
</p>

## Features

- **Rambler voice typing, built in** — GboardWu's Advanced Voice Typing is part of this patch. Rambler is selected from the start, and Gboard's own light bar (blue glow, rainbow sweep, sparkle pattern, ✕ and ✓) plays across the full toolbar.
- **Frosted Glass & Blur** — Live background blur behind the keyboard with rounded top corners, seamless gesture bar, and dark/light/auto modes.
- **Contour Glow** — ColorOS 17 top and bottom edge lighting on the keyboard panel, keys, and toolbar buttons.
- **Dynamic Enter Button** — Follows your wallpaper color (Monet), or switch to preset/custom colors or normal key glass.
- **ColorOS Icons & Font** — Uses OPPO Sans / One Sans when available, custom font size, ColorOS-style outline icons, optional gradient Writing Tools icon, and spacebar waveform.
- **Full Sub-Panel Styling** — Matches the glass look across the toolbox menu, emoji/GIF/sticker tabs, text editing, clipboard, translate, voice bar, and one-handed mode.
- **Animations, Popups & Haptics** — Smooth key press spring animations, nearby key glow, clean monochrome key popups, and optional OPPO/OnePlus O-Haptics.
- **Built-in Settings** — Adds a **ColorOS 17 UI** page right inside Gboard Settings to tweak everything live.
- **Offline Rambler** — One optional speech pack covers English, German and French. The local recognizer feeds speech and volume events into Gboard's own animated toolbar.
- **Clipboard** — Each text clip can hold 20,000 characters by default. Change the limit and set an expiry in minutes in **Gboard Settings → Patches → Clipboard**. The default expiry is one hour. Android's system clipboard and individual apps can have separate limits.

## Included Patches

The main patch includes voice typing and both clipboard controls. The default selection also adds GboardWu settings for cursor movement, toolbar buttons, snippets, vibration and other features. Web Clipboard and the LAN FTP server stay off by default.

<details>
<summary><code>Use Bluetooth Microphone</code></summary>

Enables the <code>Voice typing &gt; Use Bluetooth microphone</code> setting and its related rollout gate.
</details>

<details>
<summary><code>Latin Globe Key Ignore Interval</code></summary>

Add an independent English globe key ignore interval override for post-typing language-switch delay.
</details>

## Installation (Morphe Manager)

1. Open **Morphe Manager** → **Sources** → **+**.
2. Import the local **patches-1.1.0.mpp** bundle. A remote source will only offer this build after publication.
3. Select **Gboard** (`18.8.3.1022711984-release-arm64-v8a` XAPK), leave **ColorOS 17 UI + Rambler** checked, patch, and install. No second source is needed.
   - It installs next to your preinstalled Gboard as `dev.coloros17.gboard`. The **Package name** and **App name** options change that; use `com.google.android.inputmethod.latin` only for root-mounting.
4. Turn on **Gboard ColorOS 17** in Android's keyboard settings, switch to it, and allow the microphone.
5. Review Google's first-use notice. Online Rambler sends audio to Google. To use the local recognizer, set up a pack below.
6. Open **Gboard Settings → ColorOS 17 UI** to customize the look. **Gboard Settings → Voice typing** switches between Rambler and Standard.

> If you installed an earlier version together with the `Gboard-patches` source, remove that second source before patching.

## Offline setup

1. Open **Gboard Settings → ColorOS 17 UI → Offline Rambler**. Choose **Compact** (188 MB, Q4) or **Higher accuracy** (222 MB, Q5). Alternatively, import the exact [Q4](https://huggingface.co/qvac/TranscribePsy2-250M-EU-sub-ggufs/resolve/f1e93df6b578d31f9f48a74b588f3de6c7206cab/transcribepsy2-250m-eu-sub-q4_0-imat.gguf) or [Q5](https://huggingface.co/qvac/TranscribePsy2-250M-EU-sub-ggufs/resolve/f1e93df6b578d31f9f48a74b588f3de6c7206cab/transcribepsy2-250m-eu-sub-q5_0-imat.gguf) GGUF file. Keep the app open until verification completes. Changing packs replaces the old one after the download passes a size and SHA-256 check.
2. Leave **Rambler** selected under **Voice typing**. With a pack installed, starting a session without a validated internet connection selects the local recognizer. To try it while connected, choose **Prefer on-device even when online**. This controls Rambler routing only. Other Gboard features can still access the network.
3. Speak, then tap **✓** to finish or **✕** to discard. On-device processing uses the existing light bar, including Gboard's own device-dependent colors. Use **Remove speech pack** to reclaim storage.

The speech model recognizes multiple languages automatically. The local cleaner handles fillers, restarts, explicit corrections, spoken line breaks, numbers and simple lists in English, German and French. It uses rules and can miss ambiguous corrections. It does not include a generative rewriting model. Offline recognition needs the pack installed before losing connectivity. A session that started online may still require a retry if connectivity drops.

## Compatibility

| Requirement | Support |
| --- | --- |
| **Gboard** | `18.8.3.1022711984-release-arm64-v8a` (XAPK) only |
| **Rambler light bar** | Android 13+. Online recognition depends on Google. Local recognition needs one verified pack. |
| **Blur** | Android 12+ with cross-window blur enabled (falls back to solid glass otherwise) |
| **Contour & Spotlight Shaders** | Android 13+ GPU shaders (software fallback on older versions) |
| **O-Haptics** | OPPO / OnePlus devices with OPlus linear motor (optional, off by default) |

## Credits

This repository is a GPLv3 derivative of two projects. It is not affiliated with or endorsed by either maintainer, so please report problems with this patch here and not to them.

- [`lunar-os/coloros17-gboard-patches`](https://github.com/lunar-os/coloros17-gboard-patches) — the ColorOS 17 interface
- [`jasonwu1994/Gboard-patches`](https://github.com/jasonwu1994/Gboard-patches) (GboardWu) v5.1.1 — Advanced Voice Typing / Rambler and the optional extras
- [Morphe](https://morphe.software/)
- [QVAC TranscribePsy2 250M EU sub](https://huggingface.co/qvac/TranscribePsy2-250M-EU-sub-ggufs) and [qvac-fabric-speech.cpp](https://github.com/tetherto/qvac-fabric-speech.cpp). See [native build and notices](native/offline-rambler/) for the pinned runtime, Apache-2.0 and MIT licenses.
- [`ItosEO/COUI-Kit`](https://github.com/ItosEO/COUI-Kit)
- [`syedarhamraza/one-dialer`](https://github.com/syedarhamraza/one-dialer)

## License

Licensed under the [GPLv3](LICENSE). See [NOTICE](NOTICE) for the additional terms that apply to the included code.
