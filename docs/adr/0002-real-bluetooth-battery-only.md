# Show real Bluetooth battery readings only (no fake telemetry or ANC toggles)

Monster Airmars XKT26 earbuds do not expose a documented public BLE/GATT protocol for separate left/right/case battery levels or remote ANC/Game Mode control. The v1 app displays only the real battery percentage reported by Android's standard Bluetooth stack (and omits remote ANC/Game Mode controls) rather than fabricating estimates or non-working buttons.

## Consequences

- The popup uses the two-column iOS layout with real earbuds battery under the earbuds and an honest `—` under the charging case slot unless a future **Diagnostic Scan** reveals real manufacturer telemetry.
