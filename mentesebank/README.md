# Menteşebank

**What happens if you fold your phone while you are sending money?**

Menteşebank is a small Android demo of one bank transfer that survives folding, unfolding, split screen, a lost connection and process death. *Menteşe* is Turkish for hinge.

> Menteşebank is an invented bank. There is no real money, account, person or SMS in this app, and it is not affiliated with any bank.

## Why

From April 2027, Google Play requires apps to meet at least [Tier 3 of the adaptive app quality guidelines](https://developer.android.com/docs/quality-guidelines/adaptive-app-quality/tier-3) on foldables. Apps that do not meet it can no longer publish or update. Existing apps that are not updated stay downloadable. ([Announcement](https://developer.android.com/blog/posts/google-play-adaptive-quality-standards))

For a bank, "keeps its state when folded" is not only about layout. It also covers a one-time code that is running out and a payment that is halfway through.

## What it does

| # | Behaviour | How |
|---|---|---|
| 1 | Recipient, amount, note and scroll position survive a fold | `SavedStateHandle`, `rememberSaveable`, and [`FoldContinuity.kt`](app/src/main/java/com/samedhrmn/mentesebank/ui/components/FoldContinuity.kt) for the parts Compose does not cover |
| 2 | The SMS code does not get extra time | The deadline is stored, not a counter. The screen computes `deadline - now` |
| 3 | Money is not sent twice | One operation id per transfer, created and saved before the first request |
| 4 | Accounts and detail are side by side when there is room | One Navigation 3 back stack, drawn with Material 3 Adaptive. The window size decides, not the device type |
| 5 | A transfer can be completed in split screen | The same rule: the app only looks at its own window |

### How a transfer stays single

1. The form creates an operation id and saves it before it is used. Pressing the button again with an unchanged order reuses the id. A changed order gets a new one.
2. Before the confirmation is sent, the id is written to a small file. Saved instance state is not enough here, because it is lost when the user swipes the app away.
3. If no answer arrives, the app says that the result is unknown. It does not guess and it does not resend.
4. When the app comes back, even as a new process, it asks for the status of that id first. It sends again only if the bank answers that it is still waiting for the code, and with the same id.

**The real protection belongs on the server.** A client can be killed, copied or modified, so only the server can guarantee that an id is processed once. In this demo [`FakeBankServer`](app/src/main/java/com/samedhrmn/mentesebank/server/FakeBankServer.kt) plays that role inside the app's own process. It keeps its ledger in a file and returns the first result for a repeated id.

The SMS code itself is never written to saved state. A fold keeps it in memory. After process death it has to be typed again.

### Details that folding revealed

- On Android 17 a fold sometimes recreates the activity and sometimes only resizes its window. Both paths have to work, and both lose text field focus and the keyboard. The app brings them back, unless the user had closed the keyboard.
- `ScrollState` is cut down to the shorter range of the other screen and stays there. Fold and unfold would lose the position, so the app remembers where the user really was.
- The default back behaviour of the list-detail scene leaves the app from a two-pane form. The app uses `PopLatest` instead.

## Try it

**Demo settings** on the first screen chooses what happens to the next transfer: everything works, the bank is slow, the answer is lost, the request is lost, or the bank declines it. The code arrives as a simulated SMS on the screen. The interface is in Turkish.

## Build

You need JDK 17 or newer and the Android SDK with platform 37.0.

```
./gradlew installDebug
```

Kotlin, Jetpack Compose, Material 3 Adaptive and Navigation 3, in one module, with `targetSdk 37`.

## Tests

```
./gradlew testDebugUnitTest            # no device needed
./gradlew connectedDebugAndroidTest    # foldable emulator
ANDROID_HOME=/path/to/sdk scripts/fold-e2e.sh
```

Last run: 26 December 2026, Android 17 (API 37) emulators. Every test below was run and passed.

| Suite | What it proves | 1:1 foldable (2076×2152) | 4:3 foldable (2688×2016) |
|---|---|---|---|
| Unit, 19 tests | One payment for repeated and simultaneous confirmations, lost answer, lost request, new process, code deadline | passed (JVM) | passed (JVM) |
| Instrumented, 15 tests | Real posture changes at every step, locked fold, rotation combined with folding, keyboard, scroll position, split screen, window widths from 411 to 1000 dp | passed | passed |
| `fold-e2e.sh` | The emulator's hinge moved at every step, a locked fold, the process killed on the form and on the code screen, the app force-stopped while the result is unknown | passed | passed |

These tests cover the state, folding, rotation and split screen parts of Tier 3. Resizing in desktop windowing, external keyboard, mouse and stylus were not tested.

## Limits

- Tested on emulators only, not on a physical foldable.
- There is no login, card, loan or real backend. This is a demo of one flow, not a banking app template.
- Closing the emulator shows the lock screen. The tests either wake the outer screen right away or leave it locked on purpose.

## License

[MIT](LICENSE)
