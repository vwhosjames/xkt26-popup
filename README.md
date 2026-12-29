# XKT26 Popup

A simple, open-source Android companion app for **Monster Airmars XKT26** TWS earbuds that shows a smooth, iOS-style floating **Connection Popup** when your earbuds connect.

Tested target: **Redmi 12 (Android 15 / Xiaomi HyperOS)**.

## Features

- **iOS-style Connection Popup**: Rounded bottom-sheet card (Light mode matching iOS 16, Dark mode matching iOS 17) with smooth slide-up animation, subtle floating earbuds artwork, close (`X`) button, outside-tap dismiss, and configurable auto-dismiss timer.
- **Honest Battery Reading**: Displays only the real Bluetooth battery percentage reported by Android (or an unavailable state). No fabricated left/right/case estimates and no fake ANC/Game Mode controls.
- **HyperOS-friendly Connection Listener**: Toggleable foreground service with a quiet `"Listening for XKT26"` notification so Android 15 / Xiaomi HyperOS does not kill Bluetooth monitoring in the background.
- **Cooldown Window**: Prevents repeated popup spam on rapid reconnects (default 10s).
- **Custom Target Support**: Automatically matches paired devices containing `XKT26` or `Monster`, or lets you manually pick any paired Bluetooth device in Settings.
- **Read-only Diagnostic Scan**: Optional BLE advertisement inspector to check whether your earbuds broadcast any undocumented telemetry.
- **Swappable Artwork**: Earbuds and charging case visuals live in a single isolated Compose component (`EarbudsArtwork.kt`) so you can easily replace them with custom PNG/WebP/Lottie assets.

## Redmi 12 / Xiaomi HyperOS Setup

After installing the APK:

1. Open **XKT26 Popup** and tap each item in the **Permissions** checklist:
   - **Bluetooth Connect** — allows detecting your earbuds and battery reading.
   - **Display over other apps** — allows showing the floating popup card.
   - **Notifications** — required for the quiet foreground listener notification on Android 13+.
   - **Battery: No restrictions** — keeps background detection alive.
2. *(Recommended on HyperOS)* Open **App info → Autostart** (or **Background autostart**) and enable it so the **Connection Listener** restarts cleanly after reboots or aggressive memory cleanup.
3. Tap **Test Popup** on the Home screen to preview the animation in Light or Dark mode.

## Limitations & Hardware Research

Verified on **Redmi 12 (Android 15 / HyperOS)** with **Monster Airmars XKT26 (`04:68:3B:A4:BC:AD`)**:
- Chipset manufacturer ID: `1494` (`0x05D6` — Zhuhai Jieli), **`[BR/EDR]` Bluetooth Classic only** (no BLE advertisements).
- Standard Android Bluetooth reliably exposes a **single combined earbud battery percentage** (when reported by the headset). Separate Left / Right / Charging Case percentages are not exposed, so the popup shows real earbuds `%` and `—` for the case.
- Connecting to `JL_SPP (fe010000-1234-5678-abcd-00805f9b34fb)` always returns a fixed 24-byte stub (`03 01 00 03 00 00 00 03 02 00 06 08 05 04 03 02 01 03 03 00 03 FF FF FF`), emits no event bytes on touch toggles/case events, and does not respond to Jieli RCSP (`FE DC BA ... EF`), `0x03` TLV queries, or `AT\r\n` on either `JL_SPP` or `Standard SPP (00001101)`.
- Full `btsnoop_hci.log` capture (15,743 packets) confirms only standard HFP handshake plus `AT+IPHONEACCEV=1,1,9` (single 10%-step battery value) and **zero** vendor packets when switching Game Mode, Music Mode, or ANC — so automatic mode detection is not possible on this hardware.
- Because of this, hardware **Game Mode / ANC / Transparency** switching stays on the earbuds' touch controls (see the in-app **Controls & LED Guide**), while the app provides real Android-side **Quick Audio Controls** and **Sound Presets** (`Balanced`, `Super Bass`, `Vocal`, `Gaming`).

## Building Locally

Requirements: **JDK 17+**, **Android SDK (API 35)**.

```bash
./gradlew testDebugUnitTest assembleDebug
```

The debug APK is generated at `app/build/outputs/apk/debug/app-debug.apk`.

## License

[MIT](LICENSE)
