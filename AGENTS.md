# CVT Temperature Monitor - Agent Guidance

## Essential Commands
- Build debug: `./gradlew assembleDebug`
- Build release: `./gradlew assembleRelease`
- Unit tests: `./gradlew test`
- Instrumented tests: `./gradlew connectedAndroidTest`
- Lint: `./gradlew lint`
- Clean: `./gradlew clean`

## Project Structure
- **App module**: `app/` contains all source code
- **Source**: `app/src/main/java/ru/shlyahten/cvt/`
  - Architecture: Repository/UseCase pattern
  - Key packages:
    - `bluetooth` — `BluetoothSppClient.kt` (RFCOMM/SPP client)
    - `config` — `VehicleConfigs.kt` (PID/vehicle registry)
    - `data/repository` — `ObdRepository.kt` (interface + impl)
    - `domain` — `model/ObdModels.kt`, `usecase/ObdUseCases.kt` (ReadCvtTemperature, ReadOilDegradation, ManageObdConnection)
    - `elm` — `Elm327Session.kt` (AT command engine), `ElmResponseParser.kt`
    - `obd` — `PidSpec.kt`, `CvtTempParser.kt`, `ExpressionEvaluator.kt`, `ObdPayloadDecoder.kt`, `ObdVariableMapping.kt`, `CvtPid2103.kt`
    - `ui` — `MainViewModel.kt`, `PermissionsScreen.kt`, `MainActivity.kt` (Compose UI), `theme/`
    - `model` — `ErrorType.kt`
- **Configuration**: `app/src/main/java/ru/shlyahten/cvt/config/VehicleConfigs.kt` (PID definitions)

## Important Notes
- **minSdkVersion**: 26 (Android 8.0) per `app/build.gradle.kts`
- **Language**: Kotlin with Jetpack Compose (UI in `ui/` package)
- **Build system**: Gradle Kotlin DSL (`build.gradle.kts` files)
- **JDK**: 21 (per CI `.github/workflows/android.yml`; `gradle.properties` sets memory/encoding, not Java version)
- **CI** (`.github/workflows/android.yml`): On push/PR runs unit tests + lint + builds debug APK; on push to `main`/`master` also builds release APK, auto-generates semantic version tag, and creates GitHub Release.
- **Foreground service & overlay**: `CvtOverlayService` runs as a foreground service (`connectedDevice` type) with a draggable floating overlay widget. Supports ignition autostart via `BootReceiver` (handles Teyes ACCON, FYT, BOOT_COMPLETED, QUICKBOOT), Bluetooth 2 auto-activation on head units, keep-alive, persistent notification, and demo mode for widget testing.
- **Adding new PID**: Edit `VehicleConfigs.kt` — add a `VehicleConfig` entry containing a `PidConfig` with `modeAndPid`, `headerHex`, `formulas`, and `valueIndex`/`valueLength` (byte offset and length of the PID payload value; e.g., `CVT_2103_TEMP_COUNT_BYTE_INDEX = 13` for temp).

## Testing
- Unit tests: `src/test/` (12 test files covering OBD, ELM, temp parsing, degradation, Bluetooth, demo mode, keep-alive)
- Instrumented tests: `src/androidTest/` (1 file: `ExampleInstrumentedTest.kt`)
- Test runner: `AndroidJUnitRunner` (default in `defaultConfig`)
- Compose UI testing: Includes `androidx.compose.ui.test.junit4`

## Development Workflow
1. Make changes to source
2. Verify with lint: `./gradlew lint`
3. Run unit tests: `./gradlew test`
4. For UI changes, run instrumented tests on device/emulator: `./gradlew connectedAndroidTest`
5. Build APK: `./gradlew assembleDebug` (or `assembleRelease`)