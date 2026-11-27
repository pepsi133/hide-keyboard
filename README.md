# Hide Keyboard

An Android keyboard that is only a thin bar. Select it when the on-screen keyboard is in your way, for example when you dictate or write with a stylus.

- No permissions: no network, no storage, no microphone.
- It never reads or writes text.
- No settings screen and no configuration.
- Android 11 or later.

## What it does

- **Thin bar.** When Hide Keyboard is the selected keyboard, a 20 dp dark bar replaces the keyboard.
  - Tap the bar to go back to the previous keyboard.
  - Long-press the bar to open the system keyboard picker.
- **Dictation apps keep working.** Some dictation apps show their button only while a keyboard is open. The bar counts as an open keyboard, so those apps continue to work.
- **Toggle from the app icon.** Open the Hide Keyboard icon to switch between Hide Keyboard and your previous keyboard. You can connect the icon to a gesture, for example a back-tap action that opens an app.
- **Optional silent toggle.** An app that is not the active keyboard can change the keyboard without the picker only through an accessibility service. If you turn on "Hide Keyboard toggle" in Accessibility, the icon switches in both directions with no picker. The service cannot read the screen (`canRetrieveWindowContent="false"`) and receives no accessibility events. If the service is off, the switch to Hide Keyboard opens the system keyboard picker.

## Install

1. Install the APK, or build it yourself.
2. Open Settings, then the on-screen keyboard list, and enable Hide Keyboard.
3. Select Hide Keyboard from the keyboard picker when you need it.

Optional, for the silent toggle:

1. Open Settings, then Accessibility, then Installed apps.
2. Turn on "Hide Keyboard toggle".
3. If Android shows a "Restricted setting" message, open App info for Hide Keyboard, open the three-dot menu, and tap "Allow restricted settings". Then do steps 1 and 2 again. Android shows this message only for apps that you install from a file.

## Build

The build uses `javac`, `keytool`, `d8`, `aapt`, `aapt2`, `zipalign` and `apksigner`. It does not use Gradle.

You need a JDK 11 or later, Android SDK build-tools and one SDK platform.

```sh
export ANDROID_HOME=/path/to/android-sdk
./build.sh           # app.apk
./build.sh bundle    # app.apk and app.aab, needs BUNDLETOOL=/path/to/bundletool-all.jar
```

You can put the variables in a `local.env` file next to `build.sh`. Git ignores that file. `build.sh` lists all variables at its top.

The first build creates a signing key at `~/.android/hide-keyboard.jks`. Keep that file, because an update must have the same signature as the installed app. Set `KS_PASS` to your own password before the first build if you plan to share your builds.

## Known limits

- **Lock screen.** If Hide Keyboard is selected and your lock screen needs a typed password, you cannot type it there. Select a normal keyboard before you lock the phone, or use a PIN, pattern or fingerprint.
- **Keyboard closes in some apps.** In some apps, a tap on the bar switches the keyboard but the new keyboard does not open. Tap the text field to open it.
- **Any app can start the toggle.** The launcher activity is exported, so another app can switch your keyboard. It cannot do more than that.

## How it works

All code is in `src/eu/zeglen/hidekeyboard/`.

| Class | Role |
|---|---|
| `HideKeyboardService` | The input method. Its view is the bar, padded above the navigation bar. |
| `ToggleActivity` | The invisible launcher activity. It starts the toggle and closes. |
| `ToggleService` | The optional accessibility service. It only calls `SoftKeyboardController.switchToInputMethod`. |
| `PickerActivity` | A transparent activity that opens the system keyboard picker when the service is off. |

The bar must stay above the navigation bar. If the navigation bar covers the keyboard window, Android leaves that window out of the accessibility window list, and dictation apps then see no keyboard.

## Privacy

See [PRIVACY.md](PRIVACY.md). The app collects nothing and has no network access.

## License

MIT. See [LICENSE](LICENSE).
