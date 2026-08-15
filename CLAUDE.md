# DnsToggle — Claude Code Project Context

## What this app does

A minimal Android app (minSdk 28 / targetSdk 34, Kotlin) that toggles
the system Private DNS setting between a custom hostname and Automatic.
It has no background services and essentially zero passive power draw.

## Branch strategy

- `main` — stable, always matches the latest release tag
- `dev` — active development; merge into main when releasing

## Current release: v1.1.0

## Architecture

### Key files

| File | Role |
|---|---|
| `DnsController.kt` | Singleton. All reads/writes to `Settings.Global` live here. Shared by `MainActivity` and `DnsTileService` so state is never duplicated. |
| `MainActivity.kt` | Single-screen UI: toggle `ImageButton` + status `TextView`. Registers a `BroadcastReceiver` in `onResume`/`onPause` to refresh the UI when toggled from the notification. |
| `DnsTileService.kt` | Quick Settings tile. Bound by the system only while the QS panel is open. |
| `NotificationHelper.kt` | Posts a silent ongoing notification showing the active hostname when custom DNS is on; cancels it when DNS returns to Automatic. |
| `ToggleReceiver.kt` | `BroadcastReceiver` (not exported) fired by the notification Toggle action. Calls `DnsController.toggle()`, updates the notification, pings the QS tile, and sends a local `DNS_CHANGED` broadcast so `MainActivity` can refresh while in the foreground. |
| `activity_main.xml` | Vertical `LinearLayout` with the toggle `ImageButton` and a `dns_status_text` `TextView` below it. |
| `dialog_manage_addresses.xml` | Dialog layout inflated on long-press. Contains a `LinearLayout` (`address_list_container`) populated dynamically and an `add_address_button`. |
| `item_dns_address.xml` | Row layout for each saved hostname: `RadioButton`, host label `TextView`, edit `ImageButton`, delete `ImageButton`. |

### Settings.Global keys used

- `private_dns_mode` — `"hostname"` (custom) or `"opportunistic"` (Automatic)
- `private_dns_specifier` — the active hostname

### SharedPreferences (`dns_toggle_prefs`)

- `host_list` — newline-delimited list of saved hostnames
- `selected_host` — which hostname the toggle targets
- Default host: `p2.freedns.controld.com`

## Permissions

- `WRITE_SECURE_SETTINGS` — cannot be granted via UI; requires a one-time ADB grant (see README). Checked via `SecurityException` catch in `DnsController.toggle()`.
- `POST_NOTIFICATIONS` — requested at runtime on Android 13+ in `MainActivity.onCreate()`.

## Notification design decisions

- Channel importance: `IMPORTANCE_LOW` (silent, no heads-up, no badge)
- `setShowBadge(false)` on the channel — note: only takes effect on fresh installs; existing installs need "Clear data" to pick it up
- Notification is shown **only when custom DNS is active** — cancelled automatically when DNS returns to Automatic
- Toggle action fires `ToggleReceiver` via a non-exported `PendingIntent`

## Build

No Gradle wrapper in the repo. Build with system Gradle:

```bash
echo "sdk.dir=$ANDROID_HOME" > local.properties
gradle assembleDebug
# Output: app/build/outputs/apk/debug/app-debug.apk
```

Requires Gradle 8.9+. Homebrew currently ships 9.x which works fine.
Gradle 10+ is not yet supported by the AGP version in this project.

## Localization

All user-facing strings live in `res/values/strings.xml` (English default).
Language-specific overrides go in `res/values-<locale>/strings.xml` — Android
picks the right file automatically based on device language and falls back to
the default if a locale is not present.

Currently supported locales:

| Directory | Language |
|---|---|
| `values/` | English (default) |
| `values-it/` | Italian |
| `values-de/` | German |

To add a new language, copy `values/strings.xml` into `values-<locale>/` and
translate the string values (not the `name` attributes).

## Approaches considered and rejected

- **Activity aliases for dynamic launcher icon** — Android supports swapping
  the launcher icon at runtime via `PackageManager.setComponentEnabledSetting()`
  on `<activity-alias>` entries. Rejected because the launcher refresh is
  asynchronous (2–10 second lag, varies by launcher) and can cause the icon
  to briefly disappear from the home screen. The persistent notification was
  chosen instead as a more reliable and instant status indicator.

## Release process

1. Do all work on `dev`, commit and push
2. On the last `dev` commit before merge, ensure `versionCode` and `versionName` in `app/build.gradle` are bumped
3. Merge `dev` into `main` with `--no-ff`
4. Tag the merge commit (e.g. `git tag v1.x.x`)
5. Push `main` and the tag
6. Build the APK, copy to `DnsToggle.apk`, create GitHub release with `gh release create`
