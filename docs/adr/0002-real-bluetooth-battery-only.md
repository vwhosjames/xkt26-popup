# Show real Bluetooth battery readings only (no fake telemetry or ANC toggles)

Monster Airmars XKT26 earbuds do not expose a documented public BLE/GATT protocol for separate left/right/case battery levels or remote ANC/Game Mode control. The v1 app displays only the real battery percentage reported by Android's standard Bluetooth stack (and omits remote ANC/Game Mode controls) rather than fabricating estimates or non-working buttons.

## Consequences

- Verified on Redmi 12 (Android 15 / HyperOS) via `dumpsys bluetooth_manager`: Monster Airmars XKT26 (`04:68:3B:A4:BC:AD`) registers as **`[BR/EDR]` (Bluetooth Classic only)**, not `[LE]` or `[DUAL]`, so it does not broadcast BLE advertisements.
- **Reopened (2026-12-25):** Deeper inspection of `dumpsys bluetooth_manager` revealed **`Manufacturer = 1494` (`0x05D6` Zhuhai Jieli)** and custom Classic RFCOMM/SPP UUID **`fe010000-1234-5678-abcd-00805f9b34fb`** (Jieli RCSP / `JL_SPP`). A read-only RFCOMM probe is being run first to verify which telemetry and mode commands this XKT26 firmware actually answers before adding any firmware toggle buttons.
- Until confirmed by the probe, the popup displays real HFP earbuds battery under the earbuds and an honest `—` under the charging case slot.
