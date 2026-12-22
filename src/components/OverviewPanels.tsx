import type { ProjectFile } from '../lib/androidProject';

interface ArchitectureViewProps {
  files: ProjectFile[];
  onOpenFile: (path: string) => void;
}

const MODULES = [
  {
    title: '01. Exact Contact Mapping',
    file: 'app/src/main/java/com/rgassistant/app/contacts/ContactsRepository.kt',
    summary:
      'Queries ContactsContract.CommonDataKinds.Phone locally and reads CONTACT_ID, DISPLAY_NAME_PRIMARY, and NUMBER together from the same cursor row into an immutable ContactRecord.',
  },
  {
    title: '02. Hinglish & Duplicate Disambiguation',
    file: 'app/src/main/java/com/rgassistant/app/contacts/ContactMatcher.kt',
    summary:
      'Handles Devanagari transliteration, Hindi/English relation synonyms (mummy/mom/मम्मी, papa/dad/पापा), and strict fuzzy thresholds. Never guesses when multiple contacts or numbers match; returns NotFound for "Contact nahi mila".',
  },
  {
    title: '03. Calling Command Parser',
    file: 'app/src/main/java/com/rgassistant/app/voice/CommandParser.kt',
    summary:
      'Extracts contact names from natural Hindi, English, and Hinglish phrasing ("Hey RG, Mummy ko call lagao", "Call Rohit Sharma"), handles clarification replies ("doosra", "home wala"), and rejects non-calling requests.',
  },
  {
    title: '04. Real SIM Calling & Fallback',
    file: 'app/src/main/java/com/rgassistant/app/calling/CallManager.kt',
    summary:
      'Executes Intent.ACTION_CALL with the exact verified ContactRecord number when CALL_PHONE is granted, or opens Intent.ACTION_DIAL otherwise. Reports failure honestly if Android refuses or cannot resolve the intent.',
  },
  {
    title: '05. Offline Speech & Mature Male TTS',
    file: 'app/src/main/java/com/rgassistant/app/voice/VoiceSpeaker.kt',
    summary:
      'Prefers offline Indian-locale (hi-IN / en-IN) male voice packs with natural rate (0.94x) and lower pitch (0.88f). Works with OfflineSpeechRecognizer (Android 12+ on-device API and EXTRA_PREFER_OFFLINE).',
  },
  {
    title: '06. Background "Hey RG" Service',
    file: 'app/src/main/java/com/rgassistant/app/service/WakeWordService.kt',
    summary:
      'Runs an Android 14+ microphone foreground service with a quick Turn Off notification action, pauses during phone calls and TTS playback, and exposes a clean WakeWordEngine interface for a drop-in Vosk/Porcupine local model.',
  },
];

const PERMISSIONS = [
  {
    name: 'READ_CONTACTS',
    purpose: 'Read real saved contact ID, name, and phone number locally on the device.',
    fallback: 'No contacts queried and no calls placed until granted.',
  },
  {
    name: 'CALL_PHONE',
    purpose: 'Place direct SIM calls via Android Intent.ACTION_CALL.',
    fallback: 'Safely opens the system dialer (ACTION_DIAL) with the exact matched number.',
  },
  {
    name: 'RECORD_AUDIO',
    purpose: 'Listen locally for "Hey RG" and calling commands. Never recorded or uploaded.',
    fallback: 'Voice trigger paused until permission is granted.',
  },
];

export function ArchitectureView({ files, onOpenFile }: ArchitectureViewProps) {
  const fileSet = new Set(files.map((f) => f.path));

  return (
    <div className="mx-auto max-w-5xl px-6 py-8">
      <div className="mb-8">
        <h2 className="text-2xl font-semibold tracking-tight text-[#E6EDF3]">
          Calling Assistant Architecture
        </h2>
        <p className="mt-2 max-w-2xl text-sm leading-6 text-[#93A1B5]">
          Every component processes data locally on the Android device. No contact records, audio streams, or call requests leave the phone.
        </p>
      </div>

      <div className="divide-y divide-[#1E2736] border-t border-b border-[#1E2736]">
        {MODULES.map((mod) => {
          const exists = fileSet.has(mod.file);
          return (
            <div
              key={mod.title}
              className="flex flex-col justify-between gap-3 py-5 sm:flex-row sm:items-start"
            >
              <div className="max-w-2xl">
                <h3 className="text-sm font-semibold text-[#E6EDF3]">{mod.title}</h3>
                <p className="mt-1.5 text-sm leading-6 text-[#93A1B5]">{mod.summary}</p>
              </div>
              {exists && (
                <button
                  type="button"
                  onClick={() => onOpenFile(mod.file)}
                  className="shrink-0 self-start rounded-lg border border-[#263244] bg-[#121821] px-3 py-1.5 font-mono text-xs text-[#60A5FA] transition-colors hover:bg-[#192230] whitespace-nowrap cursor-pointer"
                >
                  Open file
                </button>
              )}
            </div>
          );
        })}
      </div>

      <div className="mt-10">
        <h3 className="text-lg font-semibold text-[#E6EDF3]">
          Runtime Permissions Declared
        </h3>
        <p className="mt-1 text-sm text-[#93A1B5]">
          No SMS, call logs, storage, photos, location, camera, or messaging permissions are requested.
        </p>

        <div className="mt-4 overflow-x-auto border border-[#1E2736] rounded-lg">
          <table className="w-full text-left text-sm">
            <thead>
              <tr className="border-b border-[#1E2736] bg-[#10161F] text-xs font-medium text-[#8B98AB]">
                <th className="px-4 py-3">Permission</th>
                <th className="px-4 py-3">Purpose</th>
                <th className="px-4 py-3">If Denied</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-[#1E2736]">
              {PERMISSIONS.map((perm) => (
                <tr key={perm.name} className="hover:bg-[#10161F]/60">
                  <td className="px-4 py-3 font-mono text-xs text-[#E6EDF3] whitespace-nowrap">
                    {perm.name}
                  </td>
                  <td className="px-4 py-3 text-[#C5D0DF]">{perm.purpose}</td>
                  <td className="px-4 py-3 text-[#93A1B5]">{perm.fallback}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </div>
    </div>
  );
}

export function DeviceSetupView() {
  const steps = [
    {
      number: '01',
      title: 'Extract ZIP and open in Android Studio',
      body: 'Click "Download Android ZIP" in the top bar (direct file: /downloads/RG-Assistant-Android.zip), extract RG-Assistant-Android.zip, and open the folder in Android Studio Ladybug or newer with JDK 17. Gradle 8.10.2 syncs automatically via gradle/wrapper/gradle-wrapper.properties.',
    },
    {
      number: '02',
      title: 'Build the APK',
      body: 'In Android Studio, select Build → Build Bundle(s) / APK(s) → Build APK(s). Your installable APK is written to app/build/outputs/apk/debug/app-debug.apk. You can also run ./gradlew test assembleDebug locally after wrapper initialization.',
    },
    {
      number: '03',
      title: 'Install on your Vivo Y39 5G (Android 15 / Funtouch OS 15)',
      body: 'USB method: enable Developer options (tap Build number 7 times in About phone → Software information), enable USB debugging, select Vivo Y39 5G in Android Studio, and click Run. Direct APK method: copy app-debug.apk to Downloads, tap it in Files, allow Install unknown apps, and install.',
    },
    {
      number: '04',
      title: 'Download offline Hindi & English voice packs',
      body: 'Open RG Assistant → Settings → Voice Packs (or phone Settings → System → Languages & input → On-device speech recognition) and install English (India) and Hindi (India) for both speech recognition and Speech Services by Google TTS.',
    },
    {
      number: '05',
      title: 'Configure Vivo Funtouch OS 15 background power settings',
      body: 'Open RG Assistant → Settings → Open Battery Optimization Settings and select Unrestricted. Also open Vivo Settings → Battery → Background power consumption management → RG Assistant and allow high background power usage so "Hey RG" is not killed.',
    },
    {
      number: '06',
      title: 'Verification scope (honest status)',
      body: 'Static checks passed across all Kotlin, XML, Gradle, permission, and resource files (including fixing Devanagari nukta char literals, _uiState initialization order, Android 15 edge-to-edge padding, monochrome notification icon, and Main-thread TTS callbacks). This cloud sandbox has no JDK, Gradle, or Android SDK, so APK compilation and live SIM call testing must be run in Android Studio and on your Vivo Y39 5G.',
    },
  ];

  return (
    <div className="mx-auto max-w-4xl px-6 py-8">
      <div className="flex flex-wrap items-start justify-between gap-4">
        <div>
          <h2 className="text-2xl font-semibold tracking-tight text-[#E6EDF3]">
            Build &amp; Vivo Y39 5G Setup
          </h2>
          <p className="mt-2 max-w-2xl text-sm leading-6 text-[#93A1B5]">
            Follow these steps to compile RG Assistant into an APK, install it on your Vivo Y39 5G, and verify offline voice recognition and real SIM calling.
          </p>
        </div>
        <a
          href="/downloads/RG-Assistant-Android.zip"
          download="RG-Assistant-Android.zip"
          className="shrink-0 rounded-lg bg-[#3B82F6] px-4 py-2 text-xs font-semibold text-white transition-colors hover:bg-[#2563EB] whitespace-nowrap"
        >
          Direct ZIP Download
        </a>
      </div>

      <div className="mt-8 divide-y divide-[#1E2736] border-t border-b border-[#1E2736]">
        {steps.map((step) => (
          <div key={step.number} className="grid gap-3 py-5 sm:grid-cols-[56px_1fr]">
            <div className="font-mono text-sm font-medium text-[#60A5FA] tabular-nums">
              {step.number}
            </div>
            <div>
              <h3 className="text-sm font-semibold text-[#E6EDF3]">{step.title}</h3>
              <p className="mt-1.5 text-sm leading-6 text-[#93A1B5]">{step.body}</p>
            </div>
          </div>
        ))}
      </div>
    </div>
  );
}
