# AppLock – Take Control

Temporarily lock selected apps so you can focus. Two native apps, because OS-level locking can't be done cross-platform.

| | Android (`android/`) | iOS (`ios/`) |
|---|---|---|
| UI | Kotlin + Jetpack Compose | SwiftUI |
| Enforcement | Accessibility Service: when a locked app reaches the front it is sent Home and a lock screen with countdown is shown | Family Controls + ManagedSettings shields (iOS itself blocks the app) |
| Auto-unlock | Recomputed on every check from a monotonic clock, plus a foreground service and a backup alarm; survives reboot | DeviceActivity monitor extension, run by iOS even if the app is closed |
| App list | Your launchable apps with icons and names | Apple's system picker (apps with icons, categories, websites). Apple does not allow apps to read app names themselves |
| Min. duration | 1 minute (5 min preset) | 15 minutes (iOS limit; 5 min is disabled) |
| Emergency | Dialer, telecom and emergency packages are never blockable or listed; lock screen has an Emergency call button | Phone app is filtered out; Emergency SOS and lock-screen emergency call can't be shielded by Screen Time |

## Build

**Android**: open `android/` in Android Studio (Ladybug or newer), let it sync, run on a device. Then go through the in-app disclosure and switch AppLock on under Settings → Accessibility. If sideloaded and the switch is greyed out: App info → ⋮ → Allow restricted settings.

**iOS**: `brew install xcodegen && cd ios && xcodegen generate`, open `AppLock.xcodeproj`, set your Team, run on a real device (Screen Time APIs don't work in the simulator). Development works with the development Family Controls entitlement. To ship on the App Store, request the **Family Controls (Distribution)** entitlement from Apple for the app and all three extensions. Change the bundle ids / App Group `group.com.takecontrol.applock` if you use your own.

## AI planner
Works offline (parses things like "study 45 minutes", "until 5 PM", "sleep 2 hours"). Optionally add your own Anthropic API key in Settings to use Claude (`claude-haiku-5-5`). The result is only a suggestion; the user approves it before locking. For production, route this through your own backend instead of storing a key on the device.

## Honest limitations
- **Not compiled or run on a device in this environment** (no Android SDK / Xcode here). The Kotlin parses cleanly and the on-device planner was compiled and tested on the JVM, but expect a few fix-ups on first build. Test enforcement on real hardware.
- Android: a user can switch the accessibility service off in system settings; the app detects this and refuses to start locks (it shows "off"), but cannot stop it mid-session. Google Play requires an Accessibility declaration and in-app disclosure (included); review is strict.
- Android: the block screen is launched after sending the app Home; some OEMs restrict background activity starts, in which case the user still lands on Home with a toast.
- iOS: the shield screen shows the unlock time, not a live ticking countdown (iOS doesn't allow it). The AI can recommend categories but cannot pre-select specific apps, as Apple hides app identities from apps.
- "End session" exists on both platforms (a confirmation dialog), as requested.

## Get an installable APK without Android Studio
Upload this folder to a new GitHub repository (keep `.github/` at the top). Open the Actions tab, run "Build Android APK", and download `AppLock-debug-apk` when it finishes. Unzip it, copy `app-debug.apk` to your phone, and open it (allow "install unknown apps" when asked). If the build fails, open the failed step and send me the error text; first builds often need one or two small fixes.
