# Bolo Kit

**Offline Hindi voice for budget Android phones.** Bolo Kit turns spoken Hindi into text and reads Hindi text aloud, with no internet and no cloud bill, on phones with 3 to 4 GB of memory.

बोलो किट: सस्ते Android फ़ोन के लिए बिना इंटरनेट हिंदी में सुनना और बोलना।

> Status: first version (0.1.0). It builds, its tests pass, and the demo app runs on a 3 GB phone simulator. It has not yet been tested on a real phone; see [Test results](#test-results).

**Try it:** download `bolokit-demo.apk` from the [Releases page](../../releases) and follow [TRY-ON-YOUR-PHONE.md](TRY-ON-YOUR-PHONE.md).

## Who it is for

- Developers building apps for Hindi speakers who use low-cost phones: farming, health, banking help, learning, shop and delivery apps.
- Places with weak or costly mobile data, where a cloud voice service is slow or too expensive per minute.
- Anyone who needs voice data to stay on the phone for privacy.

## What it does

| Part | What it does | How |
|---|---|---|
| `HindiListener` | Listens to the microphone and gives you Hindi text, live, sentence by sentence | Vosk engine with the small Hindi model (42 MB) |
| `Transcriber` | Turns a recorded voice note (WAV) into text | Same engine |
| `HindiSpeaker` | Reads Hindi text aloud | The phone's own built-in Hindi voice (no extra download in most phones) |
| `ModelInstaller` | Unpacks the model inside the app on first run | Plain Java zip, with protection against unsafe zip files |
| `SpeechEngine` | One small interface, so other engines can be plugged in later | |

Nothing in Bolo Kit uses the internet. The only permission is the microphone.

## Quick start

1. Add the `bolokit` module to your Android project (a ready-made package will follow once the project is published).
2. Put the free Hindi model zip in your app's `src/main/assets/` folder. The demo app's build downloads it for you (`vosk-model-small-hi-0.22.zip`, from [alphacephei.com/vosk/models](https://alphacephei.com/vosk/models)).
3. Use it:

```kotlin
// Load once, off the main thread (takes a few seconds the very first time).
val modelDir = ModelInstaller.fromAssets(context, "vosk-model-small-hi-0.22.zip")
val engine = VoskEngine(modelDir)

// Listen (needs the RECORD_AUDIO permission).
val listener = HindiListener(context, engine)
listener.start(object : HindiListener.Callback {
    override fun onPartial(text: String) { liveText.text = text }
    override fun onSentence(text: String) { messages.append(text) }
})
// ... later
listener.stop()

// Speak.
val speaker = HindiSpeaker(context)
speaker.speak("नमस्ते! आपका ऑर्डर कल पहुँच जाएगा।")

// Clean up in onDestroy.
speaker.shutdown()
listener.awaitStopped()   // off the main thread
engine.close()
```

If the phone's Hindi voice is not downloaded, `speaker.status` is `NEEDS_VOICE_DOWNLOAD` and `speaker.openVoiceSettings(activity)` opens the screen where the user can download it for free.

## Demo app

`demo/` is a one-screen app: tap the button and speak Hindi to see the words, or type Hindi and tap to hear it. It uses plain Android views with no extra libraries, to stay light on budget phones.

```
./gradlew :demo:assembleDebug      # needs the Android SDK
```

## Test results

| Test | Where | Result |
|---|---|---|
| Library compiles against Android's public classes | Cloud computer, Dec 11 2026 | Pass |
| Unit tests (13: text reading, model unpacking, zip safety, WAV reading, splitting long text) | Cloud computer | 12 pass, 1 needs a model (below) |
| Load a small Vosk model (English, 68 MB unpacked) | Cloud computer, 4 CPU cores | Loaded in 0.34 s; app memory rose by about 130 MB (92 → 221 MB, peak 231 MB) |
| Process 10 s of audio | Cloud computer | 0.42 s |
| Demo app with the Hindi model, 3 GB phone simulator (Android 10) | GitHub Actions, Dec 12 2026 | Opened in 0.6 s; Hindi model unpacked and loaded in 2.0 s on first run; app memory 180 MB; no crash |
| Same, 4 GB phone simulator (Android 10) | GitHub Actions, Dec 12 2026 | Opened in 0.6 s; model ready in 2.0 s; app memory 177 MB |
| Listening accuracy with real Hindi speech | | **Not tested yet** (the simulator has no microphone input) |
| Hindi model on a real 3 to 4 GB phone | | **Not run yet** |

The cloud computer numbers come from an English model of the same small size. The simulator numbers use the real Hindi model. A simulator on a fast computer is quicker than a budget phone, so real phones will take longer to load.

The workflow in `.github/workflows/phone-test.yml` builds the demo and runs it on phone simulators with 3 GB and 4 GB of memory on every change, recording load time and memory. GitHub runs it for free on public projects.

You can also test on any Android phone connected by USB: `./gradlew :demo:assembleDebug && ./tools/emulator-check.sh`.

## How accurate is it?

The small Hindi model gets roughly 1 word in 5 wrong on public test sets (word error rate 20.9% on the IITM set, 24.7% on MUCS, as published by Vosk). That is fine for commands, search and short messages, and weaker for long free speech. Accuracy can be improved by giving the engine a word list for your app; that is planned.

## Licences

| Part | Licence | Business use |
|---|---|---|
| Bolo Kit (this code) | Apache 2.0 | Yes |
| Vosk library (`com.alphacephei:vosk-android`) | Apache 2.0 | Yes |
| Vosk small Hindi model 0.22 | Apache 2.0 | Yes |
| JNA | Apache 2.0 / LGPL 2.1 (your choice) | Yes |
| Phone's built-in Hindi voice | Part of the phone; your app only asks it to speak | Yes |

Many free Hindi voice models (for example Piper's Hindi voices and Meta's MMS) do not allow business use, which is why Bolo Kit uses the phone's own voice.

## Plans

- [ ] Run the phone simulator tests and publish the numbers
- [ ] Shruti engine (Apache 2.0, about 30 MB, Hindi and Hinglish) as a second choice for listening
- [ ] Custom word lists for better accuracy in an app
- [ ] An optional natural-sounding Hindi voice that is free for business use
- [ ] A ready-made package (JitPack or Maven Central)

## Support Bolo Kit

Bolo Kit is free. If it helps your app or your company, you can support it on GitHub Sponsors (link coming soon). Companies that want help adding offline Hindi voice to their app can get in touch through GitHub.

## Contributing

Issues and pull requests are welcome, especially test results from real budget phones: phone model, memory, Android version and the lines `tools/emulator-check.sh` prints.
