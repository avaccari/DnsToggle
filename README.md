# DNS Toggle

*Built with Claude — because why write code at 2am when an AI can
do it and pretend it was fun?*

A minimal Android app for toggling Private DNS, with a status label,
a persistent notification, and a Quick Settings tile.

## Features

### Main screen

- **Status icon**: shows a green closed lock when a custom DNS hostname
  is active, or a gray open lock when Private DNS is set to Automatic.
- **Status label**: displayed below the icon — reads "Private DNS: \<hostname\>"
  when a custom address is active, or "Private DNS: Automatic" otherwise.
  Always reflects the live system state, not just what this app last set.
- **Tap** the icon: switches Private DNS between Automatic and the
  currently selected hostname.
- **Long-press** the icon: opens a list of saved DNS hostnames. Tap an
  entry to select it as the toggle target, or use the pencil/trash icons
  to edit or remove it. "+ Add address" adds a new entry. The list starts
  with `p2.freedns.controld.com` pre-loaded.

### Persistent notification

When a custom DNS hostname is active, a silent ongoing notification
appears in the notification shade showing the active hostname and a
**Toggle** action button. Tapping Toggle switches DNS back to Automatic
and dismisses the notification. Tapping the notification body opens the
app. The notification disappears automatically when DNS is set to
Automatic.

- No sound, no heads-up pop-up, no badge on the app icon.
- Updates instantly when the state changes from any source (app, tile,
  or notification button).
- On Android 13 and higher, the app requests notification permission on
  first launch.

### Quick Settings tile

The same toggle is available in the pull-down shade. Pull down twice,
tap the pencil/edit icon in Quick Settings, find "DNS Toggle", and drag
it into your active tiles. After that, tapping it toggles Private DNS
without opening the app. The tile stays in sync with the app and
the notification.

### Address list

Unlike the Android Settings UI (which only remembers one hostname at a
time), this app keeps its own list so you can switch providers without
retyping. The list and the currently selected entry are stored in the
app's own SharedPreferences and survive reboots. Uninstalling the app
resets the list back to just `p2.freedns.controld.com`.

### Localization

The app is fully localized. The UI automatically switches language based
on the device locale. Currently supported languages:

- English (default)
- Italian
- German

## Why a one-time setup step is required

Android treats Private DNS as a protected setting. No third-party app —
not even with the user's consent — can write it without holding the
`WRITE_SECURE_SETTINGS` permission, and that permission cannot be
granted by tapping "Allow." It can only be granted from a computer via
ADB. This is a one-time step per install; the grant survives reboots
and stays in place until the app is uninstalled.

## 1. Build and install the app

Two ways to do this — pick one.

### Option A: Android Studio (simplest, largest download)

1. Install [Android Studio](https://developer.android.com/studio).
2. Open this `DnsToggle` folder as a project (File > Open).
3. Let Gradle sync (Studio will offer to generate the Gradle wrapper if
   it's missing — accept it).
4. Connect your phone via USB with Developer Options > USB debugging
   enabled, and authorize the computer when prompted on the phone.
5. Click Run in Android Studio.

### Option B: Command line via Homebrew (macOS, lightweight, no IDE)

This needs only a JDK, the Android SDK command-line tools, and Gradle —
roughly 1 GB total instead of several GB for the full IDE.

```bash
# 1. JDK 17 (Android Gradle Plugin 8.x requires it)
brew install openjdk@17
echo 'export JAVA_HOME="$(brew --prefix openjdk@17)"' >> ~/.zshrc

# 2. Android SDK command-line tools only (no Studio, no emulator)
brew install --cask android-commandlinetools
echo 'export ANDROID_HOME="$(brew --prefix)/share/android-commandlinetools"' >> ~/.zshrc
echo 'export PATH="$PATH:$ANDROID_HOME/cmdline-tools/latest/bin:$ANDROID_HOME/platform-tools"' >> ~/.zshrc
source ~/.zshrc

# 3. Accept licenses and install just what this project needs
yes | sdkmanager --licenses
sdkmanager "platform-tools" "platforms;android-34" "build-tools;34.0.0"

# 4. Gradle itself (this project doesn't ship the wrapper jar)
brew install gradle
# Requires Gradle 8.9 or higher. Homebrew currently provides Gradle 9.x,
# which works. Gradle 10+ is not yet supported by the Android Gradle Plugin
# version used in this project.
```

Then, from inside the `DnsToggle` folder:

```bash
echo "sdk.dir=$ANDROID_HOME" > local.properties
gradle assembleDebug
```

This produces `app/build/outputs/apk/debug/app-debug.apk`. Connect your
phone (USB debugging enabled, computer authorized), then:

```bash
adb install app/build/outputs/apk/debug/app-debug.apk
```

`adb` comes from the `platform-tools` package installed above, so no
separate install is needed for the permission step below.

## 2. Grant the permission (one time, per install)

With the phone connected and `adb devices` showing it as authorized, run:

```
adb shell pm grant com.avaccari.dnstoggle android.permission.WRITE_SECURE_SETTINGS
```

That's it. From now on, tapping the app icon or the notification Toggle
button silently switches Private DNS with no further prompts.

If you ever uninstall and reinstall the app, repeat this command.

## Notes

- Requires Android 9 (API 28) or higher — Private DNS didn't exist
  before that.
- If the permission hasn't been granted yet, tapping the icon shows a
  toast with the exact command to run.
- The app writes two settings when toggling on: `private_dns_specifier`
  (set to the selected hostname) and `private_dns_mode` (set to
  `hostname`). Toggling off just sets `private_dns_mode` back to
  `opportunistic` (Android's internal name for "Automatic").
- The notification channel is created with low importance (silent, no
  heads-up) and badge display disabled. If you installed an earlier
  version of the app, clear app data once (Settings → Apps → DNS Toggle
  → Clear data) for the badge-off setting to take effect.
