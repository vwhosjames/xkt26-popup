# Show real Bluetooth battery readings only (no fake telemetry or ANC toggles)

Monster Airmars XKT26 earbuds do not expose a documented public BLE/GATT protocol for separate left/right/case battery levels or remote ANC/Game Mode control. The v1 app displays only the real battery percentage reported by Android's standard Bluetooth stack (and omits remote ANC/Game Mode controls) rather than fabricating estimates or non-working buttons.

## Consequences

- Verified on Redmi 12 (Android 15 / HyperOS) with **Monster Airmars XKT26 (`04:68:3B:A4:BC:AD`, `Manufacturer = 1494 / 0x05D6` Zhuhai Jieli)**:
  - Registers as **`[BR/EDR]` (Bluetooth Classic only)** — no BLE advertisements.
  - Connects over `JL_SPP (fe010000-1234-5678-abcd-00805f9b34fb)` and immediately emits a fixed 24-byte init packet: `03 01 00 03 00 00 00 03 02 00 06 08 05 04 03 02 01 03 03 00 03 FF FF FF`.
  - Sends **zero** event packets during 20s passive listening while toggling Game Mode / ANC / placing an earbud in the case.
  - Returns **zero** bytes in response to Jieli RCSP (`FE DC BA ... EF`, flags `0xC0`/`0x80`/`0x00`), TLV zero-length queries (`03/01/02/04/00`), and `AT\r\n` on both `JL_SPP` and `Standard SPP (00001101)`.
  - Verified via full `btsnoop_hci.log` capture (15,743 packets): the headset sends only standard HFP handshake plus a single battery report (`AT+IPHONEACCEV=1,1,9`, 10% step resolution, no case/L/R keys) and **zero** vendor AT/AVRCP/AVDTP packets when toggling Game Mode, Music Mode, or ANC.
- Therefore, v1.1.0 keeps hardware Game Mode and ANC on the earbuds' built-in touch gestures, displays real HFP earbuds battery under the earbuds and honest `—` under the charging case slot, and provides only real Android-side controls (Quick Audio Controls, Sound Presets, and Controls & LED Guide).
