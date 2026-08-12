# DNS Toggle

A single-icon Android app for toggling Private DNS, with a matching
Quick Settings tile.

- **Tap** the icon: switches Private DNS between Automatic and the
  currently selected custom hostname. The icon shows green (closed lock)
  when Private DNS is set to your currently selected hostname, and gray
  (open lock) otherwise — including when custom DNS is active but pointing
  to a different address than the one selected in this app.
- **Long-press** the icon: opens a list of saved DNS hostnames. Tap an
  entry to select it as the toggle target, or use the pencil/trash icons
  next to each entry to edit or remove it, or "+ Add address" to add a
  new one. The list starts out with `p2.freedns.controld.com` already in
  it.
- **Quick Settings tile**: the same toggle is also available in the
  pull-down shade. Pull down twice (or tap the pencil/edit icon in Quick
  Settings), find "DNS Toggle" among the available tiles, and drag it
  into your active tiles. After that, tapping it there toggles Private
  DNS instantly without opening the app — the tile stays in sync with
  whatever the app icon shows.

Unlike the Android Settings UI (which only remembers one hostname at a
time), this app keeps its own list of hostnames on the phone, so you can
switch which provider you toggle to without retyping it.

## Why a one-time setup step is required

Android treats Private DNS as a protected setting. No third-party app —
not even with the user's consent — can write it without holding the
`WRITE_SECURE_SETTINGS` permission, and that permission cannot be granted
by tapping "Allow." It can only be granted from a computer via ADB. This
is a one-time step per install; the grant survives reboots and stays in
place until the app is uninstalled.

## 1. Build and install the app

Two ways to do this — pick one.

### Option A: Android Studio (simplest, largest download)

1. Install [Android Studio](https://developer.android.com/studio).
2. Open this `DnsToggle` folder as a project (File > Open).
3. Let Gradle sync (Studio will offer to generate the Gradle wrapper if it's missing — accept it).
4. Connect your phone via USB with Developer Options > USB debugging enabled, and authorize the computer when prompted on the phone.
5. Click Run in Android Studio.

### Option B: Command line via Homebrew (macOS, lightweight, no IDE)

This needs only a JDK, the Android SDK command-line tools, and Gradle —
roughly 1GB total instead of several GB for the full IDE.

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

That's it. From now on, tapping the app icon on the phone silently
toggles Private DNS with no further prompts.

If you ever uninstall and reinstall the app, repeat this command.

## Notes

- Requires Android 9 (API 28) or higher — Private DNS didn't exist before that.
- If the permission hasn't been granted yet, tapping the icon shows a
  toast with the exact command to run.
- The app writes two settings when toggling on: `private_dns_specifier`
  (set to the selected hostname) and `private_dns_mode` (set to
  `hostname`). Toggling off just sets `private_dns_mode` back to
  `opportunistic` (Android's internal name for "Automatic").
- The saved address list and which one is currently selected are stored
  locally in the app's own SharedPreferences, not in the system Settings
  app — deleting/reinstalling the app resets the list back to just
  `p2.freedns.controld.com`.
