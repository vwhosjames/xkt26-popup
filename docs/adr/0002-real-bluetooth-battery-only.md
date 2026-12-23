# Show real Bluetooth battery readings only (no fake telemetry or ANC toggles)

Monster Airmars XKT26 earbuds do not expose a documented public BLE/GATT protocol for separate left/right/case battery levels or remote ANC/Game Mode control. The v1 app displays only the real battery percentage reported by Android's standard Bluetooth stack (and omits remote ANC/Game Mode controls) rather than fabricating estimates or non-working buttons.

## Consequences

- Verified on Redmi 12 (Android 15 / HyperOS) via `dumpsys bluetooth_manager`: Monster Airmars XKT26 (`04:68:3B:A4:BC:AD`) registers as **`[BR/EDR]` (Bluetooth Classic only)**, not `[LE]` or `[DUAL]`, so it does not broadcast BLE advertisements for case battery telemetry.
- The popup uses the two-column iOS layout with real earbuds battery under the earbuds and an honest `—` under the charging case slot unless future hardware revisions expose real telemetry.
