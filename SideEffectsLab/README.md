# Seminar 10 — Side-effects (Jetpack Compose)

**Project:** `SideEffectsLab`  
**Package:** `com.example.sideeffectslab`  
**Platform:** Android / Kotlin / Jetpack Compose

This project contains the six practical screens from the seminar:

1. **Splash screen** — compares a captured callback with `rememberUpdatedState` and `LaunchedEffect`.
2. **Snackbar button** — starts suspend work from a click using `rememberCoroutineScope`.
3. **Lifecycle logger** — registers and removes a `LifecycleEventObserver` using `DisposableEffect`.
4. **SideEffect and analytics** — publishes Compose state to an external analytics object after composition is applied.
5. **Scroll** — compares direct state reads with `derivedStateOf` and sends threshold events using `snapshotFlow`.
6. **Bonus: produceState** — converts a suspend fake image loader into Compose state with Loading, Success and Error states.

## Run the project

1. Open Android Studio.
2. Choose **Open** and select this `SideEffectsLab` folder (the folder containing `settings.gradle.kts`).
3. Allow Gradle sync to finish. Use JDK 17.
4. Start an Android emulator or connect an Android device.
5. Press **Run**.
6. Open **Logcat** and filter by the tag `SideEffectsLab` to inspect the required events.

The project uses Android Gradle Plugin 8.7.3, Kotlin 2.0.21, Compose BOM 2024.09.03 and compile SDK 35. Android Studio may offer to install the required SDK/build tools if they are not already installed.

## What to test and capture

- **Task 1:** Wait two seconds. Logcat should show an older captured callback version and the latest `rememberUpdatedState` callback version.
- **Task 2:** Show a snackbar, then navigate to the simulated second screen and return. Tap twice to observe how snackbar requests behave.
- **Task 3:** Toggle the logger switch repeatedly. Each registration should have a matching removal line. Also test app background/foreground for ON_STOP/ON_START.
- **Task 4:** Select Guest, Member and Admin. Check the external analytics value and SideEffect log entries.
- **Task 5:** Scroll down and up in both modes. Compare composition counters and check that the analytics event is logged once for each transition from index 0 to an index greater than 0.
- **Task 6:** Try a URL ending in `.png` (Success) and one ending in `.jpg` (Error). Change the URL and navigate away to inspect producer start/finish messages.

> The fake image loader checks the URL suffix only; it does not download a real image. The second screen in Task 2 simulates navigation within this single-activity practice app.

## Suggested Git commit sequence

Make a separate commit after completing and testing each task, as required by the assignment:

1. `Complete Task 1 - splash callback effects`
2. `Complete Task 2 - snackbar coroutine scope`
3. `Complete Task 3 - disposable lifecycle observer`
4. `Complete Task 4 - SideEffect analytics`
5. `Complete Task 5 - derivedStateOf and snapshotFlow`
6. `Complete Task 6 - produceState bonus`
7. `Add Part A theory answers and submission evidence`

## Submission checklist

- [ ] Push the project to a public GitHub repository.
- [ ] Keep one meaningful commit for each practical task.
- [ ] Add Logcat screenshots/excerpts for Tasks 1, 3, 4 and 5.
- [ ] Add your own emulator screenshots showing the six task screens.
- [ ] Review and personalize the Part A answers in `PART_A_ANSWERS.md`.
- [ ] Submit the repository URL to the teacher.

See [`PART_A_ANSWERS.md`](PART_A_ANSWERS.md) for the theory answers.
