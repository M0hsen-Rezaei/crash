# Capture feasibility test: report

Date: 17 December 2026

## Status
**The test has not run on a device yet.** There is no phone or Android SDK in the build environment, so no APK was built here.

| Check | Result |
| --- | --- |
| `:core` blank-frame tests (4) | Passed (compiled with Kotlin 2.2.21) |
| `:app` Kotlin type check against API 30 stubs | Passed, with the API 33 notification constant substituted |
| Gradle build and APK | Not run (versions in the build files are unverified together) |
| Capture on a phone | Not run |

## What the recording shows (7 s, 576x1280)
- It looks like an on-phone screen recording of the game. If the phone's own screen recorder made it, the game window is very likely **not** FLAG_SECURE, because secure windows record as black. To be confirmed.
- UI is Persian; amounts and countdown use Western digits.
- Side tabs are History, Chat and **Players** (selected). There is no "In Progress" tab, so Players is the table to read.
- Nine rows are visible. Rows are pushed out of view as bets arrive. At close, the visible rows sum to about IRR 66.9M, while the sampled frames showed at least 21 distinct bets totalling about IRR 73.6M.
- No round total was seen on screen.
- The betting button is orange while open and grey with a "bets closed" label from somewhere between 2.1 s and 1.5 s on the countdown, so betting closes before the countdown ends.
- After a crash the table shows the previous round in green with profits until it resets.

## Changes to the architecture
1. Table section: Players instead of In Progress.
2. Freeze the total when the button turns grey during the countdown, not when the countdown reaches zero. Use button colour, since ML Kit's Latin model cannot read the Persian label.
3. Collect rows only while the countdown is visible and the button is orange; ignore the green results table.
4. Always label the figure "visible subtotal".
5. Countdown visibility plus button colour replace a text-based betting-window signal.

## How to run
1. Open the folder in Android Studio and run `app`, or push it to a private GitHub repository and download the APK from the `build` workflow.
2. Tap **Start capture test**, choose **Entire screen**, switch to the game within 5 s, and stay 30 s.
3. Return to the app and read the result and sample images.

Pass: the sample images show the game table. Fail: the game area is black while status bars are visible.
The automatic verdict only detects blank frames; the images are the real evidence.
The images include your user name and balance, so crop them before sharing. They stay in app-private storage and the app has no network permission.

## Notes
The diagnostic screen uses plain Android views to stay dependency-free. Compose comes with the real UI. No OCR or overlay is included.
