<h1 align="center">ColorOS 17 Gboard Patches</h1>

<p align="center">
  Patches that turn Gboard into ColorOS 17's China ROM exclusive Breeno Keyboard.
</p>

<p align="center">
  <img src="assets/screenshots/preview.png" alt="ColorOS 17 Gboard Patches Preview" width="100%"/>
</p>

## Features

- **Frosted Glass & Blur** — Live background blur behind the keyboard with rounded top corners, seamless gesture bar, and dark/light/auto modes.
- **Contour Glow** — ColorOS 17 top and bottom edge lighting on the keyboard panel, keys, and toolbar buttons.
- **Dynamic Enter Button** — Follows your wallpaper color (Monet), or switch to preset/custom colors or normal key glass.
- **ColorOS Icons & Font** — Uses OPPO Sans / One Sans when available, custom font size, ColorOS-style outline icons, optional gradient Writing Tools icon, and spacebar waveform.
- **Full Sub-Panel Styling** — Matches the glass look across the toolbox menu, emoji/GIF/sticker tabs, text editing, clipboard, translate, voice bar, and one-handed mode.
- **Animations, Popups & Haptics** — Smooth key press spring animations, nearby key glow, clean monochrome key popups, and optional OPPO/OnePlus O-Haptics.
- **Built-in Settings** — Adds a **ColorOS 17 UI** page right inside Gboard Settings to tweak everything live.

## Installation (Morphe Manager)

1. Open **Morphe Manager** → **Sources** → **+** → **Remote**.
2. Add `INDAR-Beurre/coloros17-gboard-voice-patches` (or open [Add this source to Morphe](https://morphe.software/add-source?github=INDAR-Beurre/coloros17-gboard-voice-patches) on your phone).
3. Select **Gboard** (`18.8.3.1022711984-release-arm64-v8a` XAPK recommended), make sure **ColorOS 17 UI & Glass** is checked, patch, and install.
   - **Package Rename** is enabled by default so it installs side-by-side without conflicting with preinstalled Gboard. Disable it if you're root-mounting or using `Gboard-patches`'s own Package Rename.
4. Open **Gboard Settings → ColorOS 17 UI** to customize.

## Compatibility

| Requirement | Support |
| --- | --- |
| **Gboard** | Upstream ColorOS patch tested on `18.8.3.1022711984-release-arm64-v8a` (XAPK); this voice-compatibility fork still needs on-device validation |
| **Blur** | Android 12+ with cross-window blur enabled (falls back to solid glass otherwise) |
| **Contour & Spotlight Shaders** | Android 13+ GPU shaders (software fallback on older versions) |
| **O-Haptics** | OPPO / OnePlus devices with OPlus linear motor (optional, off by default) |

### Combine with GboardWu voice typing

Morphe Manager can apply patches from multiple sources to the same Gboard package. This source styles the keyboard but does **not** include GboardWu's voice-typing patch or supply a new dictation waveform.

1. Add this repository and [`jasonwu1994/Gboard-patches`](https://github.com/jasonwu1994/Gboard-patches) as separate sources under **Sources → + → Remote**.
2. Choose Gboard `18.8.3.1022711984-release-arm64-v8a` and enable **ColorOS 17 UI & Glass** and GboardWu's **Advanced Voice Typing** in the same patching run.
3. Disable GboardWu's **Frosted Glass** and **Rounded Keyboard Panel** to avoid overlapping visuals. Enable at most one **Package Rename** patch; for a side-by-side non-root installation, the ColorOS one is on by default.
4. In Gboard, enable the supported voice-typing mode and grant its microphone/voice-services permissions. Advanced Voice Typing may still depend on device, locale, Google services, and server availability; this patch does not bypass those requirements.

The ColorOS runtime leaves animated voice rings and unknown voice drawables to Gboard so it does not freeze or overwrite the native voice UI. Actual animation and cross-source compatibility require testing on a patched Gboard installation.

## Credits

This repository is a GPLv3 derivative of [`lunar-os/coloros17-gboard-patches`](https://github.com/lunar-os/coloros17-gboard-patches); it is not affiliated with the original maintainer or GboardWu.

- [Morphe](https://morphe.software/)
- [`jasonwu1994/Gboard-patches`](https://github.com/jasonwu1994/Gboard-patches)
- [`ItosEO/COUI-Kit`](https://github.com/ItosEO/COUI-Kit)
- [`syedarhamraza/one-dialer`](https://github.com/syedarhamraza/one-dialer)

## License

Licensed under the [GPLv3](LICENSE).
