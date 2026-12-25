package app.aaral.vault

/**
 * The single app-version constant (v0.6.7). Settings display and the
 * TDLib applicationVersion both read this, so they can never drift
 * apart again (they were 0.6.2 / 0.6.4 while the app was 0.6.5).
 * Keep in sync with pubspec.yaml and android/app/build.gradle.kts.
 */
object AppVersion {
    const val VERSION = "0.6.7"
}
