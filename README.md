# sudoku_android
Sudoku on android that has all the nice features and doesnt have adds.

## Features so far
- Unique-solution puzzle generator (Easy / Medium / Hard / Expert, by clue count)
- Row/column/box and same-digit highlighting
- Notes (pencil marks), auto-cleared when a digit is placed
- Undo, erase, mistake counter, timer (pauses when the app is in the background)
- Number pad shows how many of each digit are left
- Material You colors on Android 12+, light and dark mode

## Build
Needs JDK 17+ and the Android SDK (Android Studio installs both).

```
./gradlew assembleDebug        # APK in app/build/outputs/apk/debug/
./gradlew installDebug         # install on a connected phone
./gradlew testDebugUnitTest    # generator/solver tests
```

`gradle.properties` caps Gradle at 2 GB and compiles Kotlin in-process, so it
runs fine on an 8 GB laptop. Test on a real phone (USB or wireless debugging)
rather than the emulator to save RAM.

## Code layout
- `engine/` – solver (bitmask backtracking) and generator, no Android deps
- `game/` – game state and ViewModel (input, notes, undo, timer)
- `ui/` – Compose screens
