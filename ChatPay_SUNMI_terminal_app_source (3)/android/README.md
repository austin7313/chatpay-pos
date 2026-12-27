# ChatPay terminal app (SUNMI V2)

A small Android app that opens the ChatPay POS page full screen and connects it to the **built-in SUNMI thermal
printer** through SUNMI's official printer SDK (`com.sunmi:printerlibrary`).

A web page in Chrome cannot talk to the built-in printer: it is only reachable through SUNMI's printer service, which
needs a native app. This app is that bridge and nothing more. All payment, order and receipt logic stays on the ChatPay
server (`dashboard/pos.php`, `api/pos/*`, `services/ReceiptData.php`).

## Status: source only, not built or run

This source was written without an Android SDK or a SUNMI device, so it has **not been compiled or tested**. The web
side (`pos.php`) has been tested against a stand-in for the bridge that follows the same contract below. Expect to
build it, fix any SDK signature that differs in the version you choose, and test on a real V2.
`SunmiPrinter.kt` is the only file that touches the SUNMI SDK.

## Build

1. Install Android Studio (or Gradle 8 + JDK 17 + the Android SDK, API 34).
2. Open this `android/` folder.
3. In `app/build.gradle.kts` check the SDK version against SUNMI's documentation (https://docs.sunmi.com, "Printer
   development"), and set `START_URL` if your address differs.
4. Build > Generate Signed APK (or `./gradlew assembleDebug` for a first test).
5. Install on the V2: `adb install app-debug.apk` (enable developer options + USB debugging) or copy the APK over.
   Install needs "Android System WebView" updated on the terminal (Play Store). Any WebView from Chrome 100+ is fine.

## Contract with the page (what `pos.php` expects)

| From the page | Meaning |
| --- | --- |
| user agent contains `ChatPayTerminal/x.y` | this is a terminal: `/dashboard` opens the POS automatically |
| `ChatPayTerminal.status()` | JSON `{ready, state, model?}`. `ready:true` only when the printer service reports state 1 (normal) |
| `ChatPayTerminal.printEscPos(base64, id)` | print these ESC/POS bytes; answer later with `CPPrinter._done(id, '{"ok":..., "message":...}')` |
| `CPPrinter.refresh()` (app calls it) | printer service connected/disconnected: update the header chip |

State names the page understands: `ready`, `init`, `offline`, `no_paper`, `overheated`, `cover_open`,
`cutter_error`, `no_printer`, `error`.

## Kiosk use

The app declares the HOME category: on the V2 choose ChatPay POS as the default home app so staff land in it after
boot. The back button never closes it. For a locked terminal use SUNMI's own device-management / kiosk setting.

## Without this app

`pos.php` still works in Chrome. With no terminal app the header chip shows "Browser" (amber, never green), receipts
print through the normal browser print screen, or through the RawBT app if chosen in Printer settings. Automatic
printing is only offered for the built-in printer.
