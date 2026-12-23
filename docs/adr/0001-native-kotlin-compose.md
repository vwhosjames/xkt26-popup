# Native Kotlin and Jetpack Compose over cross-platform frameworks

We chose native Android (**Kotlin + Jetpack Compose**, `minSdk 26`, `targetSdk 35`) because the app relies on Android-specific capabilities: system overlay windows (`SYSTEM_ALERT_WINDOW`), background Bluetooth broadcast receivers, and HyperOS/Android 15 battery-optimization handling.

## Considered Options

- **Flutter / React Native**: would still require native Kotlin code for the overlay service and Bluetooth receivers while adding runtime overhead and larger APK sizes for GitHub Releases.
