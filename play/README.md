# Google Play: internal testing

This directory holds what the Play Console needs for an internal testing release. Internal testing needs no production access and allows up to 100 testers, each added by Google account email.

Policy details change. Make sure of each requirement in the Play Console.

## Before the first upload

1. **Select the application id.** It is permanent after the first upload. The manifest package is `dev.local.hidekeyboard`. Build the bundle with your own id, for example:

   ```sh
   APP_ID=io.github.example.hidekeyboard ./build.sh bundle
   ```

   A build with a different id is a different app for Android. A phone can have both installed, and each one needs its own keyboard and accessibility setup.
2. **Use a strong keystore password.** The key that signs `app.aab` becomes the upload key. Set `KS_PASS`, and keep a backup of the keystore.
3. **Publish the privacy policy at a public URL.** The file `PRIVACY.md` in the public repository is sufficient.

## Console steps

1. Create a developer account (one-time fee, identity verification).
2. Create the app: name "Hide Keyboard", type App, Free.
3. Accept Play App Signing when the console offers it.
4. Open Testing, then Internal testing. Create an email list with the testers.
5. Create a release, upload `app.aab`, and add the release notes below.
6. Complete the forms that the console requests. The answers are below.
7. Send the opt-in link to the testers. Each tester opens it once, then installs the app from the Play Store.

## Store listing

**App name** (30 characters maximum)

> Hide Keyboard

**Short description** (80 characters maximum)

> A keyboard that is only a thin bar. For dictation and stylus input.

**Full description**

> Hide Keyboard is a keyboard with no keys. When you select it, a thin bar replaces the on-screen keyboard and your app gets the screen space back.
>
> Use it when you dictate, write with a stylus, or use a hardware keyboard, and the on-screen keyboard is in your way.
>
> • Tap the bar to go back to your previous keyboard.
> • Long-press the bar to open the keyboard picker.
> • Open the app icon to switch between Hide Keyboard and your previous keyboard. You can connect the icon to a gesture.
> • Dictation apps that need an open keyboard continue to work.
>
> Private by design:
> • No permissions. No network access.
> • Never reads or writes your text.
> • No ads, no analytics, no account.
> • Open source.
>
> Optional: turn on "Hide Keyboard toggle" in Accessibility to switch keyboards from the app icon without the keyboard picker. This service only switches the keyboard. It cannot read the screen.

**Release notes**

> First test release.

**Graphics**

| File | Use |
|---|---|
| `graphics/icon-512.png` | App icon, 512 x 512 |
| `graphics/feature-1024x500.png` | Feature graphic, 1024 x 500 |

Screenshots are not in this directory. The listing needs at least two phone screenshots. Take them on a phone: one with the bar under a text field, one with the system keyboard picker that shows Hide Keyboard.

**Category:** Tools. **Tags:** keyboard, input.

## Form answers

| Form | Answer |
|---|---|
| Privacy policy | URL of `PRIVACY.md` |
| Ads | No ads |
| App access | All functions are available without an account |
| Content rating | Utility app. No user content, no violence, no purchases. Expected rating: Everyone |
| Target audience | 18 and over (the simplest selection; the app is not made for children) |
| Data safety: collects data | No |
| Data safety: shares data | No |
| News app, health app, financial features, government app | No to each |

## Accessibility service declaration

The app declares an accessibility service, and it is not an accessibility tool (`isAccessibilityTool="false"`). Play asks for a declaration for such apps.

**Purpose text for the declaration**

> Hide Keyboard uses the AccessibilityService API for one function: to switch the active input method when the user opens the app icon, through `AccessibilityService.SoftKeyboardController.switchToInputMethod()`. Android gives no other way for a non-system app that is not the active input method to switch the input method without the system picker. The service is optional and is off by default. It is declared with `canRetrieveWindowContent="false"` and receives no accessibility events, so it cannot read screen content, text or user actions. The app requests no permissions and has no network access.

**Open point.** Play policy also asks for a prominent in-app disclosure with consent before an app uses the API, and usually for a short video that shows the function. The app has no screen for a disclosure. Whether the console enforces this for internal testing is not known. If the console rejects the release, there are two choices:

- Add one disclosure screen that the app shows before it opens the Accessibility settings.
- Ship the Play build without the accessibility service. The toggle then opens the keyboard picker.
