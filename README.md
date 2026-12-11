# sudoku_android
Sudoku on android that has all the nice features and doesnt have adds.

## Features so far
- Unique-solution puzzle generator (Easy / Medium / Hard / Expert, by clue count)
- Row/column/box and same-digit highlighting
- Notes (pencil marks) in two pencil colors, e.g. to mark exclusions; auto-cleared when a digit is placed
- Undo, erase, mistake counter, timer (pauses when the app is in the background)
- Number pad shows how many of each digit are left
- Material You colors on Android 12+, light and dark mode
- Adapts to the window: board beside the controls on phones in landscape, unfolded
  foldables and tablets, with a 3x3 number pad when the side column is narrow
- Settings to switch off every helper: highlighting, mistake checking (with it off, nothing
  reveals whether a number is right until the board is full), automatic note removal,
  numbers-left counts, the second pencil and the timer

## Build
Needs JDK 17–27 (tested with 25) and the Android SDK (Android Studio installs both).
Gradle 9.9 with AGP 9.5, which compiles Kotlin itself (no `kotlin-android` plugin).

```
./gradlew --max-workers=1 assembleDebug        # APK in app/build/outputs/apk/debug/
./gradlew --max-workers=1 installDebug         # install on a connected phone
./gradlew --max-workers=1 testDebugUnitTest    # unit tests
```

GitHub Actions runs the tests and builds debug and release on every push to `main`; each
run's debug APK is attached as an artifact.

`GameUiTest` runs the real screens on the JVM with Robolectric (no emulator), at several
phone, foldable and tablet sizes, and saves screenshots to `app/build/screenshots/`.

`gradle.properties` caps Gradle at 2 GB and compiles Kotlin in-process, so it
runs fine on an 8 GB laptop. Test on a real phone (USB or wireless debugging)
rather than the emulator to save RAM.

## Code layout
- `engine/` – solver (bitmask backtracking) and generator, no Android deps
- `game/` – game state, input rules, settings and ViewModel (notes, undo, timer)
- `ui/` – Compose screens
