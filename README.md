# K5 Viewer for Android

Mirror the radio's screen on an Android phone over USB, and drive the radio
from a virtual keypad.

It's made for the UV-K1 / UV-K5 V3 running the
[F4HWN custom firmware](https://github.com/armel/uv-k1-k5v3-firmware-custom).
The app speaks the firmware's existing K5Viewer protocol (`App/k5viewer.c`,
`App/driver/keyboard.c` in the firmware repo) over the radio's native USB CDC
port. It needs no firmware changes and no third-party libraries.

## Screenshots

The UV-K1 theme. Seven more themes are picked from the gear menu: see
all of them on the [screenshots page](docs/README.md#screenshots).

| Theme | Portrait | Landscape (rotated left) | LCD only (rotated right) |
|---|---|---|---|
| UV-K1 | <img src="docs/screenshots/uvk1-portrait.png" width="160"> | <img src="docs/screenshots/uvk1-landscape.png" width="356"> | <img src="docs/screenshots/uvk1-lcd-only.png" width="356"> |

## Documentation

The [documentation page](docs/README.md) covers the
[screenshots](docs/README.md#screenshots) and the
[start-up animations](docs/README.md#start-up-animations) of every theme, the
[protocol summary](docs/README.md#protocol-summary) and how to
[build from source](docs/README.md#build--install-from-source).

## Requirements

- Firmware built with `ENABLE_FEAT_F4HWN_K5VIEWER` and `ENABLE_USB`. Every
  preset except `Custom` (Fusion, FieldOps, Transfer, Labs, Max) has both.
- An Android 8.0+ phone or tablet with USB host (OTG) support.
- A **USB-C (male) to USB-A (female) OTG adapter** and a USB-A to USB-C data
  cable. A direct USB-C to USB-C cable does not work: the radio's USB-C port
  doesn't signal the phone (no CC pull-down resistor), so the phone never
  switches to host mode and the app shows "NO RADIO". The OTG adapter forces
  host mode.

<img src="docs/otg-connection.png" width="720" alt="Phone connected to the radio through a USB-C to USB-A OTG adapter and a USB-A to USB-C cable; a direct USB-C to USB-C cable does not work">

## Install

Reading this on a computer? Scan this QR code with the phone's camera to open
the releases page on the phone:

<img src="docs/releases-qr.png" width="180" alt="QR code to https://github.com/amagnier/k5viewer-android/releases/">

1. On the phone, open the
   [releases page](https://github.com/amagnier/k5viewer-android/releases/) and
   download the `.apk` file of the latest release.
2. Open the downloaded file, from the download notification or the Files app.
3. Android asks to allow installing apps from this source (your browser or the
   Files app) the first time. Allow it, then go back and tap **Install**.
4. If Play Protect warns about an unknown app, tap **More details** then
   **Install anyway**: the app is signed by its author, not distributed through
   Google Play.

To build the APK yourself instead, see
[Build & install from source](docs/README.md#build--install-from-source).

## Usage

1. Turn the radio on and plug it into the phone.
2. Android asks whether to open **K5 Viewer** for the device. Accept, and tick
   "always" so it opens automatically next time.
3. The screen appears within a second. The two dots at the top mirror the
   radio's red and green LEDs.

| Action | Result |
|---|---|
| Tap a key | short press |
| Hold a key for 0.5 s or more | long press (e.g. hold `F` to lock) |
| Hold ▲ / ▼ | repeated presses |
| Tap the screen | cycle the backlight color (white, amber, green, dark, orange) |
| Rotate the phone left (counter-clockwise) | landscape: screen on the left, keypad on the right |
| Rotate the phone right (clockwise) | LCD only, fullscreen, no keypad |

Rotation follows the phone's auto-rotate setting, so turn auto-rotate on to
switch layouts.

PTT is not offered: the firmware rejects PTT over serial on purpose, because
the key release can't be guaranteed.

## Thanks

- [egzumer](https://github.com/egzumer/), for the [Quansheng UV-K5 firmware](https://github.com/egzumer/Quansheng_UV-K5_Firmware).
- [F4HWN](https://github.com/armel), for the F4HWN firmware for Quansheng radios.
- The [UV-K5 UV-K1 France](https://www.facebook.com/search/top?q=uv-k5%20uv-k1%20france)
  Facebook group.

## License

Copyright 2026 Antoine Magnier

Licensed under the [Apache License, Version 2.0](LICENSE), the same license as
the F4HWN firmware.
