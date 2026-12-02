<p align="center">
  <img src="dist/icon-512.png" width="96" alt="Magic Film PMCA icon">
</p>

<h1 align="center">Magic Film PMCA</h1>

<p align="center">
  <b>Magic Lantern × Analog 35mm Film Console</b> for Sony cameras running <b>PlayMemories Camera Apps</b>.<br>
  <sub>
    Based on <a href="https://github.com/voxivoid/recipe-lab-sony-pmca">Recipe Lab</a> by André Domingues · Licensed under <a href="LICENSE">GPL-3.0</a>
  </sub>
</p>

---

## Overview

**Magic Film PMCA** transforms a Sony PlayMemories Camera App (`ScalarA` / Android 2.3.7) body such as the **ILCE-7 (α7)**, **α6000**, **α6300**, **α6500**, or **α7 II** into a tactile analog film camera with a Magic Lantern-inspired firmware console — while preserving Recipe Lab's persistent Sony settings-store engine so film looks remain active in photo and video modes even after a power cycle.

### 日本語概要
Sony PlayMemories Camera Apps (PMCA) 対応カメラ（α7 / α6000 等）上で動作する、**Magic Lantern風コンソール＋35mmフィルム体験拡張版 Recipe Lab** です。厳選33本のフィルム銘柄、DXコードISO連動、M-Film背面ポケット＆ロールカウンター、カメラ上部ダイヤルによるSS/F値直接操作、撮影JPEG/ARWへのロッスレスEXIF自動刻印、実機向けの高速化チューニングを備えています。

---

## Key Features

### 1. 33 Curated Film Stocks & Simulations
Focused on iconic analog film stocks and Fujifilm simulations (with zero generic Sony creative-look clutter):

| Brand | Stocks |
|---|---|
| **Kodak (12)** | Portra 400 · Portra 160 · Portra 800 · Gold 200 · Color Plus 200 · Pro Image 100 · Ultra Max 400 · Ektar 100 · Ektachrome E100 · Kodachrome 64 · Tri-X 400 · T-Max 400 |
| **Fuji Film (8)** | Fujicolor 100 · C200 · Reala 100 · Pro 400H · Superia 400 · Superia Premium 400 · Simple Ace 400 (写ルンです) · Natura 1600 |
| **Fuji Sim (7)** | Provia · Velvia · Astia · Classic Chrome · Classic Negative · Eterna · Acros |
| **Cine (2)** | Cinestill 800T · Cinestill 50D (Blue Velvet) |
| **Ilford (2)** | HP5 · Delta 3200 |
| **Other Stocks (2)** | Agfa Vista 200 · Polaroid / Instax |

* Custom 35mm box + metallic canister (patrone) PNG artwork bundled for all stocks (`tools/generate-film-art.py`) with optional SD card overrides in `RECIPLAB/FILMS/*.PNG`.
* Clean card & panel typography that strips redundant maker prefixes when the maker header is shown above the film name, auto-sizing and wrapping across the full width.

### 2. DX-Code ISO Sync & M-Film Analog Film Roll
* **DX-Code ISO Sync**: Automatically syncs the camera's ISO sensitivity to the selected film's nominal DX box speed (`ISO 50`–`3200`), snapped to the body's supported 1/3-stop ISO list (`SonyIso`).
* **M-Film Rear Film Back (`VF_FILM_PEEK` / `VF_FILM_PURE`)**: Digital-minimalist rear pocket card with DX barcode, centered film box art, and a red 7-segment LED frame counter (`S1` half-press to peek at live view).
* **Roll Counter**: 12 / 24 / 36-exposure counter with mid-roll stock lock and rewind prompt when a roll ends.

### 3. In-App Exposure Readout & Direct Dial Control
* Live **PASM mode**, **Shutter Speed**, **Aperture (F-stop)**, and **ISO** readout across the live-view panel, Magic Lantern top OSD, SLR finder bar, and M-Film back (`SonyExposure`, `ExposureState`).
* Direct **Front/Rear Top Dial** adjustment on multi-dial bodies such as the α7 (aperture / shutter speed) plus full `[EXPO]` tab controls inside the Magic Lantern menu.

### 4. Magic Lantern Firmware Console
* **6-Tab Console (`FILM` · `OVL` · `SHOOT` · `EXPO` · `LINK` · `SYS`)** accessible via long-press `MENU`.
* **Viewfinder Modes**: Magic Lantern telemetry bar, SLR viewfinder with analog EV needle meter & 7-segment LED counter, and M-Film analog back.
* **Cropmarks & Guides**: Bundled official Magic Lantern `.BMP` cropmarks + user-supplied `RECIPLAB/CROPMKS/*.BMP`, framing grids (thirds, golden ratio, crosshair), and safe-area guides.
* **EVF Eye-Sensor Clean Mode**: Automatically hides lower UI panels when looking through the EVF (`EvfSensor`).
* **Intervalometer & 3-Frame AEB**: Automated time-lapse and exposure bracketing built directly into the camera console.

### 5. Lossless EXIF Film Stamping (`ExifFilmStamp`)
* Automatically records the simulated film stock into captured `.JPG` and `.ARW` files on a background thread (`exif-io`) with zero shutter lag:
  * **`IFD0:ImageDescription`** (ASCII): e.g. `Simulating Fujicolor 100 film (DX ISO 100)`
  * **`ExifIFD:UserComment`** (UTF-16 Unicode): e.g. `フジカラー 100 フィルムをシミュレート中 (Fujicolor 100 · DX ISO 100)`
* Strictly preserves file byte length, `MakerNote` data, and `IFD1` thumbnail offsets so Sony's in-camera Playback (`AVINDEX`) database stays intact, and never overwrites non-blank existing comments.
* Tracks `RECIPLAB/EXIF.TXT` so shots taken outside the app while a picked recipe is active are stamped automatically on the next resume.

### 6. Turbo Tuning for ScalarA (`Android 2.3.7`)
* Dedicated background `cam-io` and `exif-io` `HandlerThread`s so camera IPC never blocks key input or rendering.
* Delta `CameraEx.Parameters.createEmptyParameters()` updates for rapid dial/preview response.
* Single-View Canvas `ChipStripView`, offscreen `HintBar`/`Legend` bitmap caches, cached reflection handles, diff-guarded UI updates, and adaptive idle polling.

### 7. Upstream Core Compatibility
* Persistent Sony settings-store writes (survives camera power-off across photo & video modes).
* Wi-Fi **Transfer to phone** / **Sync recipes** compatible with **Recipe Lab Studio**.
* QR code recipe sharing & scanning (`Nayuki` + `ZXing`) and custom `.YML` recipes on the SD card.

---

## Install on Sony Camera (via Sony-PMCA-RE)

On macOS (Apple Silicon, killing `ptpcamerad` which otherwise claims the USB interface):

```zsh
cd ~/Downloads/Sony-PMCA-RE && (for i in {1..90}; do killall -9 ptpcamerad 2>/dev/null; sleep 0.5; done) & uv run --python 3.11 --with-requirements requirements.txt python3 pmca-console.py install -d libusb -f "$HOME/Desktop/RecipeLab.apk"
```

Set your camera's USB Connection mode to **MTP** before running.

---

## Build & Test

```zsh
export JAVA_HOME=/path/to/jdk17
export ANDROID_SDK_ROOT=/path/to/android-sdk
export PREBUILT_LIBS=/path/to/prebuilt-jni

# Run camera-free unit tests
./tools/test.sh

# Check version consistency
./tools/check-version.sh

# Build release APK
RELEASE=1 ./build.sh
```

See [docs/DEVELOPMENT.md](docs/DEVELOPMENT.md) for reverse-engineering notes, settings-store IDs, and toolchain setup.

---

## Credits

**Upstream Author:** [André Domingues (voxivoid)](https://github.com/voxivoid) — reverse engineering of the A6000 settings store (backup IDs, PP flag behaviour, colour-matrix measurement), Recipe Lab core app, recipes, and icon.

**Huge thanks to [ma1co](https://github.com/ma1co).** None of this would exist without his years of work reverse engineering Sony's PlayMemories camera platform:

- [Sony-PMCA-RE](https://github.com/ma1co/Sony-PMCA-RE) — the app-install channel, the updater shell used to dump camera firmware and settings, and `fwtool`.
- [OpenMemories-Platform](https://github.com/ma1co/OpenMemories-Platform) — the backup driver / OSAL bindings this app links against (vendored here as a git submodule).
- [OpenMemories-Tweak](https://github.com/ma1co/OpenMemories-Tweak) and [OpenMemories-Framework](https://github.com/ma1co/OpenMemories-Framework) — reference for `Backup_read/write`, `ScalarInput` key codes, and the `CameraEx` API.

**Thanks to [ivica00](https://github.com/ivica00)** and [bionz-x-research](https://github.com/ivica00/bionz-x-research) (MIT, © 2026 ivica00) for the picture-profile ISP approach (`jni/rlisp/`, `IspProfiles.java`, [docs/PICTURE-PROFILES.md](docs/PICTURE-PROFILES.md)).

**Thanks also to [Veres Deni Alex](https://www.veresdenialex.com/)** for Sony film-simulation recipe inspiration.

### License & Attributions

- Recipe Lab & Magic Film PMCA: [GPL-3.0](LICENSE), © 2026 André Domingues (and contributors).
- OpenMemories-Platform: MIT, © 2017 ma1co.
- [bionz-x-research](https://github.com/ivica00/bionz-x-research): MIT, © 2026 ivica00.
- [QR Code generator](https://www.nayuki.io/page/qr-code-generator-library) (`src/io/nayuki/qrcodegen`): MIT, © Project Nayuki.
- [ZXing](https://github.com/zxing/zxing) 3.3.3 (`src/com/google/zxing`): Apache-2.0, © ZXing authors.
- Inter, Archivo and Space Mono (`assets/fonts/Card*.ttf`): SIL OFL 1.1, © their project authors.
- [Magic Lantern](https://github.com/frantony/magic-lantern) open-source firmware assets (`assets/ml/logo.png`, `assets/ml/icons/*.png`, `assets/ml/cropmks/*.bmp`, `assets/fonts/MagicLanternOSD.ttf`): GPL-2.0-or-later, © 2009 Trammell Hudson & the Magic Lantern contributors (`2_1.bmp` from `dannephoto/magic-lantern_jip_hop`).
- Barlow Condensed Bold (`assets/fonts/MlBarlowCondensed-Bold.ttf`): SIL OFL 1.1, © 2017 The Barlow Project Authors (Jeremy Tribby).

Additional term under GPL-3.0 section 7(b): any copy or modified version must preserve the attribution
"Based on Recipe Lab by André Domingues" in its source notices and, where it has an interactive user interface, in
the Appropriate Legal Notices it displays.
