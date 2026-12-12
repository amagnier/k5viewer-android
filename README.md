# K5 Viewer for Android

Mirror the radio's screen on an Android phone over USB, and drive the radio
from a virtual keypad.

It's made for the UV-K1 / UV-K5 V3 running the
[F4HWN custom firmware](https://github.com/armel/uv-k1-k5v3-firmware-custom).
The app speaks the firmware's existing K5Viewer protocol (`App/k5viewer.c`,
`App/driver/keyboard.c` in the firmware repo) over the radio's native USB CDC
port. It needs no firmware changes and no third-party libraries.

## Screenshots

Eight themes, picked from the gear menu. Each one shows the firmware version
the radio reports. Quansheng-amp, Quansheng Boy, Quansheng-PIP and High contrast are shown without a radio connected.

| Theme | Portrait | Landscape (rotated left) | LCD only (rotated right) |
|---|---|---|---|
| UV-K1 | <img src="docs/screenshots/uvk1-portrait.png" width="160"> | <img src="docs/screenshots/uvk1-landscape.png" width="356"> | <img src="docs/screenshots/uvk1-lcd-only.png" width="356"> |
| High contrast | <img src="docs/screenshots/contrast-portrait.png" width="160"> | <img src="docs/screenshots/contrast-landscape.png" width="356"> | <img src="docs/screenshots/contrast-lcd-only.png" width="356"> |
| Cockpit | <img src="docs/screenshots/cockpit-portrait.png" width="160"> | <img src="docs/screenshots/cockpit-landscape.png" width="356"> | <img src="docs/screenshots/cockpit-lcd-only.png" width="356"> |
| Quansheng-amp | <img src="docs/screenshots/player-portrait.png" width="160"> | <img src="docs/screenshots/player-landscape.png" width="356"> | <img src="docs/screenshots/player-lcd-only.png" width="356"> |
| Quansheng Boy | <img src="docs/screenshots/pocket-portrait.png" width="160"> | <img src="docs/screenshots/pocket-landscape.png" width="356"> | <img src="docs/screenshots/pocket-lcd-only.png" width="356"> |
| Quansheng-PIP | <img src="docs/screenshots/wrist-portrait.png" width="160"> | <img src="docs/screenshots/wrist-landscape.png" width="356"> | <img src="docs/screenshots/wrist-lcd-only.png" width="356"> |
| Desk transceiver | <img src="docs/screenshots/desk-portrait.png" width="160"> | <img src="docs/screenshots/desk-landscape.png" width="356"> | <img src="docs/screenshots/desk-lcd-only.png" width="356"> |

## Documentation

The [documentation page](docs/README.md) covers the
[requirements](docs/README.md#requirements) (firmware build options, phone,
OTG adapter), the [start-up animations](docs/README.md#start-up-animations) of
each theme and the [protocol summary](docs/README.md#protocol-summary).

## Build & install

Check the [requirements](docs/README.md#requirements) first.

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

## Thanks

- [egzumer](https://github.com/egzumer/), for the [Quansheng UV-K5 firmware](https://github.com/egzumer/Quansheng_UV-K5_Firmware).
- [F4HWN](https://github.com/armel), for the F4HWN firmware for Quansheng radios.
- The [UV-K5 UV-K1 France](https://www.facebook.com/search/top?q=uv-k5%20uv-k1%20france)
  Facebook group.
