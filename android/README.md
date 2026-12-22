# RG Assistant — Native Android Studio Project (Kotlin)

A privacy-first, voice-controlled calling assistant built with Kotlin, Jetpack Compose, `ContactsContract`, Android `ACTION_CALL` / `ACTION_DIAL`, offline-first `SpeechRecognizer`, and `TextToSpeech` tuned for a clear, natural male voice.

## Project Structure

- `app/src/main/AndroidManifest.xml` — Strictly scoped runtime permissions (`READ_CONTACTS`, `CALL_PHONE`, `RECORD_AUDIO`) plus Android 14/15 install-time microphone foreground service declarations.
- `app/src/main/java/com/rgassistant/app/contacts/ContactsRepository.kt` — Reads `CONTACT_ID`, `DISPLAY_NAME_PRIMARY`, and `NUMBER` together from the exact same `ContactsContract.CommonDataKinds.Phone` cursor row.
- `app/src/main/java/com/rgassistant/app/contacts/ContactMatcher.kt` — Pure-Kotlin matcher for Hindi, English, Hinglish, and Devanagari aliases with strict duplicate and multi-number clarification (`Contact nahi mila` when not found).
- `app/src/main/java/com/rgassistant/app/voice/CommandParser.kt` — Calling-only command parser for `"Hey RG"`, Hindi, Hinglish, English, politeness variants, and clarification replies.
- `app/src/main/java/com/rgassistant/app/voice/OfflineSpeechRecognizer.kt` — On-device speech recognition (`EXTRA_PREFER_OFFLINE`, Android 12+ `createOnDeviceSpeechRecognizer`).
- `app/src/main/java/com/rgassistant/app/voice/WakeWordEngine.kt` — Zero-cloud local `"Hey RG"` detector plus a clean interface for plugging in an offline Vosk or Porcupine `.ppn` acoustic model.
- `app/src/main/java/com/rgassistant/app/voice/VoiceSpeaker.kt` — Android `TextToSpeech` preferring offline Indian-locale (`hi-IN` / `en-IN`) male voices with calm rate (`0.94x`) and pitch (`0.88f`).
- `app/src/main/java/com/rgassistant/app/calling/CallManager.kt` — Initiates real `Intent.ACTION_CALL` with the exact verified contact number, falling back to `Intent.ACTION_DIAL` if `CALL_PHONE` is denied. Never reports fake success.
- `app/src/main/java/com/rgassistant/app/service/WakeWordService.kt` — Foreground microphone service hardened for Android 14/15 (`SecurityException` and `ForegroundServiceStartNotAllowedException` guards).
- `app/src/test/java/com/rgassistant/app/` — Unit tests (`CommandParserTest`, `ContactMatcherTest`).

---

## 1. Extract the ZIP & Open in Android Studio

1. Download **`RG-Assistant-Android.zip`** and extract it to a folder such as `C:\Projects\RG-Assistant-Android` (Windows) or `~/Projects/RG-Assistant-Android` (macOS/Linux).
2. Open **Android Studio Ladybug / Meerkat** (or newer) with **JDK 17**.
3. Click **Open**, select the extracted folder (containing `settings.gradle.kts`, `build.gradle.kts`, and `app/`), and click **OK**.
4. Wait for **Gradle Sync** to finish.
   - `gradle/wrapper/gradle-wrapper.properties` targets **Gradle 8.10.2** (compatible with AGP 8.7.3 and Kotlin 2.0.21).
   - If you want command-line `./gradlew`, run `gradle wrapper` once locally or let Android Studio manage the Gradle distribution automatically.

## 2. Build the APK

### Option A — Android Studio (Easiest)
1. In Android Studio, click **Build → Build Bundle(s) / APK(s) → Build APK(s)**.
2. When the build finishes, click **locate** in the notification banner.
3. The installable debug APK is generated at:
   ```
   app/build/outputs/apk/debug/app-debug.apk
   ```

### Option B — Command Line (after Gradle sync)
```bash
./gradlew test assembleDebug
```
This runs the unit tests (`CommandParserTest` and `ContactMatcherTest`) and builds `app-debug.apk`.

---

## 3. Install & Set Up on Your Vivo Y39 5G (Android 15 / Funtouch OS 15)

### Install via USB (Recommended for First Test)
1. On your **Vivo Y39 5G**, open **Settings → About phone → Software information**.
2. Tap **Build number** 7 times to enable **Developer options**.
3. Open **Settings → System → Developer options** and turn on **USB debugging**.
4. Connect your Vivo Y39 5G to your computer using a USB cable and tap **Allow** on the phone prompt.
5. In Android Studio, select your **Vivo Y39 5G** in the top device dropdown and click **Run (▶)**.

### Or Install the APK File Directly
1. Copy `app-debug.apk` onto your Vivo Y39 5G (`Downloads` folder).
2. Tap `app-debug.apk` in the **Files** app.
3. If prompted, allow **Install unknown apps** for **Files**, then tap **Install**.

### Configure Permissions, Voice Packs & Funtouch OS Battery Settings
1. Open **RG Assistant** and grant only the 3 requested permissions:
   - **Contacts** (`READ_CONTACTS`)
   - **Phone** (`CALL_PHONE`) — optional; falls back to dialer if denied
   - **Microphone** (`RECORD_AUDIO`)
2. **Download Offline Hindi & English Voice Packs**:
   - Open **RG Assistant → Settings → Voice Packs** (or phone **Settings → System → Languages & input → On-device speech recognition**).
   - Download **English (India)** and **Hindi (India)** for both speech recognition and **Speech Services by Google** TTS.
3. **Keep "Hey RG" Reliable on Vivo Funtouch OS 15**:
   - Open **RG Assistant → Settings → Open Battery Optimization Settings** and set RG Assistant to **Unrestricted**.
   - On Vivo Funtouch OS 15, also open **Settings → Battery → Background power consumption management → RG Assistant** and choose **Allow high background power usage** (or **Don't restrict**), so the system does not kill the foreground microphone listener.
   - To keep it handy in Recents, swipe up into Recent Apps, pull down on the RG Assistant card, and tap **Lock**.

---

## 4. What Was Checked vs. What Must Be Tested on Your Device

### Verified Here (Static & Structural Audit)
- All XML files, manifest entries, and resource references (`@string`, `@color`, `@drawable`, `@mipmap`, `@xml`, `@style`) verified valid.
- Fixed Kotlin compiler issue in `ContactMatcher.kt` (`ड़` / `ढ़` multi-code-point literals moved out of `Char` map).
- Fixed initialization order in `AssistantController.kt` (`_uiState` before `VoiceSpeaker`) and wrapped all TTS callbacks on the Main thread.
- Added Android 15 edge-to-edge `systemBarsPadding()`, monochrome notification icon (`ic_stat_mic.xml`), and `ForegroundServiceStartNotAllowedException` / `SecurityException` guards.
- Zero dummy contacts or fake phone numbers anywhere in app runtime code.

### Cannot Run in This Cloud Sandbox (Run Locally on Your Machine / Phone)
- This environment does not include JDK 17, Kotlin compiler (`kotlinc`), Gradle, or the Android SDK, so **Gradle compilation, APK signing, and live SIM call testing must be run in Android Studio and on your Vivo Y39 5G**.
- Low-power screen-off hardware DSP wake-word detection is **not bundled** with a proprietary binary model; `OnDeviceWakeWordEngine` uses Android's local on-device `SpeechRecognizer` loop inside `WakeWordService`, and provides a clean `WakeWordEngine` interface if you later drop in a Vosk or Porcupine `"Hey RG"` acoustic model into `app/src/main/assets/`.
