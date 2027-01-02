# Use Shizuku for scheduled Bluetooth shutoff on Android 15

Android 13–15 restricts `BluetoothAdapter.disable()` and profile disconnect calls to privileged system apps, so regular third-party apps cannot reliably disconnect earbuds or turn off Bluetooth on a timer.

To support the user's alarm-safe **Bluetooth Timer** (shutting off Bluetooth so morning alarms ring through the phone speaker instead of removed earbuds), the app integrates with **Shizuku** (free, open-source, no root required) and executes `svc bluetooth disable` at the scheduled time.

## Considered Options

- **Standard Android API (`BluetoothAdapter.disable()`)**: always fails on `targetSdk 33+`.
- **Accessibility UI automation**: fragile across HyperOS updates and visually intrusive.
- **Notification reminder only**: rejected by the user in favor of real automatic shutoff.

## Consequences

- Users must install and start Shizuku (via Wireless debugging) and grant permission once before the **Bluetooth Timer** can turn off Bluetooth automatically.
