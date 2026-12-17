---
name: android-build-test
description: Build, test, lint, install and screenshot the Expense Tracker Android app on this Windows machine, and diagnose Gradle or emulator test failures. Use when building, running unit or instrumented tests, installing on the emulator, or when a test fails with "Failed to inject touch input" or a locked log file.
---

# Build and test on this machine

Windows and PowerShell. Use Android Studio's bundled JDK. The SDK is in `C:\Users\souvi\AppData\Local\Android\Sdk`, and the emulator is `Medium_Phone_API_37.0` (`emulator-5554`).

## Commands
Run Gradle through `cmd /c` and redirect to a log file. PowerShell otherwise reports Gradle's stderr as errors and truncates the output.

```powershell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
cmd /c "gradlew.bat testDebugUnitTest --console=plain > build.log 2>&1"
Get-Content build.log | Where-Object { $_ -match '^e: |BUILD|FAILED' }
```

| Goal | Task |
|---|---|
| Compile | `assembleDebug` |
| JVM and Robolectric tests | `testDebugUnitTest` |
| UI tests on the emulator | `connectedDebugAndroidTest` |
| Lint | `lintDebug` |
| Install | `installDebug` |

Results:
- Unit tests: `app/build/test-results/testDebugUnitTest/*.xml`. Read the `tests` and `failures` attributes.
- Instrumented tests: `app/build/outputs/androidTest-results/connected/debug/TEST-*.xml`. The root element is `<testsuites>`.

Delete `build.log` and any screenshots before committing. `build.log` is in `.gitignore`.

## Emulator
```powershell
$adb = "C:\Users\souvi\AppData\Local\Android\Sdk\platform-tools\adb.exe"
& $adb devices
& $adb shell input keyevent KEYCODE_WAKEUP
& $adb shell am start -n com.souvikdutta.expensetracker/.MainActivity
cmd /c "`"$adb`" exec-out screencap -p > shot.png"
```
Read `shot.png` to see the screen. `& $adb shell pm clear com.souvikdutta.expensetracker` resets the app's data.

## Known problems
- **"Failed to inject touch input"**: read the line after it in logcat (`adb logcat -d -t 3000`). It is usually "could not find any node", which means the finder is wrong, not the device. Use `onNodeWithTag(TestTags.X)` and add a tag to `ui/TestTags.kt` if needed.
- **`NoSuchMethodException: InputManager.getInstance`**: Espresso is too old for the device. Keep androidx.test ext junit at 1.3.0 or later and Espresso at 3.7.0 or later.
- **A newer Compose BOM fails `checkDebugAarMetadata` and asks for compileSdk 37.1**: only SDK 37.0 is installed. Keep the BOM unless the user agrees to install a newer SDK.
- **"The process cannot access the file because it is being used by another process"**: an earlier Gradle run still holds the log. Wait for `BUILD SUCCESSFUL` or `BUILD FAILED` in the log instead of starting a second run.
- **`AnimatedAmountText` has no text semantics**: it exposes the final amount as a content description. Assert it with `assertContentDescriptionEquals`.
- **The first build after a version catalog change is slow** (several minutes) because the configuration cache is rebuilt.
- **Writing files from PowerShell**: use `[IO.File]::WriteAllText` with `UTF8Encoding($false)`. Do not put Markdown backticks inside double-quoted PowerShell strings, because PowerShell treats them as escape characters. Use the file-writing tool for Markdown.
