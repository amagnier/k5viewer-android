# K5 Viewer for Android

Mirror the radio's screen on an Android phone over USB, and drive the radio
from a virtual keypad.

It's made for the UV-K1 / UV-K5 V3 running the
[F4HWN custom firmware](https://github.com/armel/uv-k1-k5v3-firmware-custom).
The app speaks the firmware's existing K5Viewer protocol (`App/k5viewer.c`,
`App/driver/keyboard.c` in the firmware repo) over the radio's native USB CDC
port. It needs no firmware changes and no third-party libraries.

## Screenshots

Three themes, picked from the gear menu. Each one shows the firmware version
the radio reports.

| Theme | Portrait | Landscape (rotated left) | LCD only (rotated right) |
|---|---|---|---|
| Handheld | <img src="docs/screenshots/handheld-portrait.png" width="160"> | <img src="docs/screenshots/handheld-landscape.png" width="356"> | <img src="docs/screenshots/handheld-lcd-only.png" width="356"> |
| Desk transceiver | <img src="docs/screenshots/desk-portrait.png" width="160"> | <img src="docs/screenshots/desk-landscape.png" width="356"> | <img src="docs/screenshots/desk-lcd-only.png" width="356"> |
| Cockpit | <img src="docs/screenshots/cockpit-portrait.png" width="160"> | <img src="docs/screenshots/cockpit-landscape.png" width="356"> | <img src="docs/screenshots/cockpit-lcd-only.png" width="356"> |

## Requirements

- Firmware built with `ENABLE_FEAT_F4HWN_K5VIEWER` and `ENABLE_USB`. Every
  preset except `Custom` (Fusion, FieldOps, Transfer, Labs, Max) has both.
- An Android 8.0+ phone with USB host (OTG) support.
- A **USB-C (male) to USB-A (female) OTG adapter** and a USB-A to USB-C data
  cable. A direct USB-C to USB-C cable does not work: the radio's USB-C port
  doesn't signal the phone (no CC pull-down resistor), so the phone never
  switches to host mode and the app shows "NO RADIO". The OTG adapter forces
  host mode.

## Build & install

```sh
echo "sdk.dir=/path/to/android/sdk" > local.properties   # or set ANDROID_HOME
./gradlew assembleDebug
adb install app/build/outputs/apk/debug/app-debug.apk
```

You can also copy `app-debug.apk` to the phone and open it there.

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

## Protocol summary

| Direction | Bytes | Meaning |
|---|---|---|
| phone → radio | `55 AA 00 00` | keepalive (sent every 250 ms) |
| phone → radio | `AA 55 03 kk` | short press of key `kk` (`KEY_Code_e`) |
| phone → radio | `AA 55 04 kk` | long press |
| radio → phone | `F0\|flags AA 55 02 lenH lenL (idx + 8 bytes)… 0A` | screen diff |

The 1024-byte frame is a row-major 128×64 bitmap: 16 bytes per row, bit 0 is
the leftmost pixel, and a set bit is a dark pixel. Flags: bit 0 = deep sleep,
bit 1 = red LED, bit 2 = green LED. The radio only transmits while the host
asserts DTR, and the app sets it when it connects.
