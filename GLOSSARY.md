# XKT26 Popup Companion

An open-source Android companion app that shows an iOS-style floating popup with live connection status and battery level when Monster Airmars XKT26 earbuds connect.

## Language

**Paired Target**:
A Bluetooth audio device matched by default name pattern (`XKT26` or `Monster`) or explicitly chosen by the user to trigger the **Connection Popup**.
_Avoid_: Device, headset, accessory

**Connection Popup**:
The transient iOS-style bottom-sheet card displayed over other apps when the **Paired Target** connects, showing its custom label, animated earbuds visual, close action, and **Battery Reading**.
_Avoid_: Modal, toast, banner

**Battery Reading**:
The actual charge level reported by the **Paired Target** over standard Bluetooth telemetry, or an unknown state when no reading is available.
_Avoid_: Estimated percentage, case estimate, mock battery

**Case Reading**:
The charging case's battery state displayed alongside the earbuds in the **Connection Popup**; shown as unavailable (`—`) unless real case telemetry is received.
_Avoid_: Fake case percent, guessed charge

**Connection Listener**:
The user-toggleable background monitor that watches for the **Paired Target** connecting and triggers the **Connection Popup** even when the app is closed.
_Avoid_: Daemon, background worker, watcher

**Cooldown Window**:
The brief suppression period after a **Connection Popup** appears, during which repeated reconnect events for the same **Paired Target** do not trigger another popup.
_Avoid_: Debounce, rate limit, snooze

**Diagnostic Scan**:
An optional read-only check of raw Bluetooth broadcasts from the **Paired Target** used to verify whether undocumented per-earbud or case telemetry exists.
_Avoid_: Pairing scan, control mode

**Sound Preset**:
An Android-side audio tuning profile (`Balanced`, `Super Bass`, `Vocal`, `Gaming`) applied to playback output via standard Android audio effects rather than earbuds firmware.
_Avoid_: Firmware EQ, ANC mode, earbuds DSP

**Controls Guide**:
The in-app reference sheet listing the **Paired Target**'s built-in touch gestures, LED indicator states, and factory reset steps.
_Avoid_: Remote controls, button remapper

**Battery Widget**:
A compact home-screen card showing the **Paired Target**'s connection state and latest real **Battery Reading** without opening the app.
_Avoid_: Shortcut, live tile

**Low Battery Alert**:
A single notification sent once per connection session when the **Paired Target**'s **Battery Reading** drops to or below the configured threshold (default 20%).
_Avoid_: Battery alarm, spam warning

**Find Sound**:
A pulsing high-frequency tone played through the currently connected **Paired Target** to help locate misplaced earbuds within Bluetooth range.
_Avoid_: GPS tracker, Bluetooth radar

**Connect Automation**:
Optional Android-side actions run when the **Paired Target** connects or disconnects, such as restoring volume/preset, auto-playing media, opening a chosen app, or lowering speaker volume on disconnect.
_Avoid_: Firmware macro, earbuds script

**Ambient Track**:
A user-imported local audio file (such as MP3, M4A, or WAV) played in a loop alongside Spotify or YouTube without requesting Android Audio Focus.
_Avoid_: Built-in rain only, background music

**Bluetooth Timer**:
A scheduled countdown or clock time that turns off Android Bluetooth via Shizuku so alarms play through the phone speaker instead of removed earbuds.
_Avoid_: Sleep timer, media auto-pause

**Multi-Audio Shortcut**:
A quick action opening Xiaomi HyperOS's Sound Assistant where users can enable Multiple audio sources so YouTube and Spotify play simultaneously.
_Avoid_: Audio mixer hack
