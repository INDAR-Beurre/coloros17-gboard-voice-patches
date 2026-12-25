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

### ColorOS + Rambler voice and waveform fusion

The blue Hex Dot Scope listening animation and rainbow processing bar in the example screenshots come from **Rambler Waveform Animation**, not this ColorOS patch or GboardWu alone. This repository remains the ColorOS styling source; install all three sources in **one** Morphe Expert-mode patching run:

1. Add [ColorOS 17](https://morphe.software/add-source?github=INDAR-Beurre/coloros17-gboard-voice-patches), [GboardWu](https://morphe.software/add-source?github=jasonwu1994/Gboard-patches), and [Rambler Enhancements](https://morphe.software/add-source?github=abotmaker/gboard-rambler-enhancements) under **Sources → + → Remote**.
2. Turn on **Expert mode** in Morphe's settings. Patch Gboard `18.8.3.1022711984-release-arm64-v8a` (ARM64 XAPK recommended) with **ColorOS 17 UI & Glass**, GboardWu's **Advanced Voice Typing**, and **Rambler Waveform Animation** selected together. Do not patch separate APKs in succession.
3. Disable GboardWu's **Frosted Glass** and **Rounded Keyboard Panel**. Select **only one Package Rename** patch (ColorOS Package Rename is on by default for side-by-side non-root installation); leave Rambler's **App Name & ID** off.
4. In the patched keyboard's Gboard settings, choose **Voice typing → Dictation type → Rambler**, grant microphone access, then force-stop and restart the patched Gboard. GboardWu's Advanced Voice Typing defaults to its **Advanced** backend, not Rambler.
5. Open **Rambler Enhancements → Waveform Animation** in the patched keyboard's settings. Choose **Hex Dot Scope** while listening and a processing effect such as **Flow**, then configure colors/glow for the look you want. If Rambler Enhancements says **Rambler is off**, tap **Turn on**.

If dictation still looks unchanged, confirm the patched keyboard rather than preinstalled Gboard is active, the patching result lists all three feature patches, and **Dictation type** is **Rambler**. Google services, supported language, server availability, and the device's voice payload can also limit Rambler. The ColorOS runtime leaves tagged voice rings and unknown voice drawables to Gboard.

**Validation:** A local Morphe Desktop run with the published ColorOS v1.0.2, GboardWu, and Rambler Enhancements v4.0.0 bundles applied all three features and one Package Rename to the recommended Gboard target; patching, rebuilding, and signing succeeded with no failed patches. The combined keyboard and live waveform have **not** been verified on a responsive device. The previous emulator encountered system-app hangs and a patched-signature rejection; this build success is not a claim of working on-device dictation.

## Credits

This repository is a GPLv3 derivative of [`lunar-os/coloros17-gboard-patches`](https://github.com/lunar-os/coloros17-gboard-patches); it is not affiliated with the original maintainer or GboardWu.

- [Morphe](https://morphe.software/)
- [`jasonwu1994/Gboard-patches`](https://github.com/jasonwu1994/Gboard-patches)
- [`ItosEO/COUI-Kit`](https://github.com/ItosEO/COUI-Kit)
- [`syedarhamraza/one-dialer`](https://github.com/syedarhamraza/one-dialer)

## License

Licensed under the [GPLv3](LICENSE).
