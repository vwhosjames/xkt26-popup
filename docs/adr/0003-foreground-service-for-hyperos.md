# Use a toggleable foreground service for HyperOS / Android 15 reliability

The **Connection Listener** runs inside a user-toggleable foreground service with a quiet persistent notification rather than relying solely on manifest-declared Bluetooth broadcast receivers.

## Considered Options

- **Manifest broadcast receivers only**: avoids a persistent notification, but Xiaomi HyperOS and modern Android background restrictions frequently kill or delay broadcasts after the app is swiped away.

## Consequences

- Users on Redmi 12 / HyperOS see a minimal `"Listening for XKT26"` notification while background detection is enabled, and can turn it off in Settings.
