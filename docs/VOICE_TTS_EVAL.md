# Offline voice (TTS) evaluation: Hindi and Indian English

19 Dec 2026. Goal: replace the robotic Android system voice (`Speaker.kt`) with an offline voice that sounds close to a warm human teacher, runs on a low-end phone (OPPO, 720p, about 4 GB RAM) and can ship commercially.

**Listen first:** `docs/review/voice_samples/index.html` (open it on a laptop or copy the folder to the phone). The same 10 sentences are read by every candidate. It has a blind mode (names hidden, order shuffled) and 1–5 ratings you can copy out. 120 A/B clips, a 10-voice picker and 6 expression-tag clips, 4.5 MB in total (AAC, 40 kbit/s mono).

**I could not listen to anything.** The numbers below are objective proxies (a recogniser reading the audio back, pitch movement, speed, memory). A person has to make the final call on warmth and naturalness.

## Recommendation

**Primary: Supertonic 3 (int8 build from sherpa-onnx), run through the sherpa-onnx `OfflineTts` already linked in the app (aar 2.0.4, same version tested here).**

- One 99M-parameter model speaks both Hindi and English, with the same 10 voices (F1–F5, M1–M5) in both languages. The teacher keeps one voice when switching language.
- It reads Devanagari characters directly. It needs no phonemizer, so the espeak-ng problem below does not apply. Nukta (मज़ेदार, ग़लती, पिज़्ज़ा) and schwa deletion came back correctly through the recogniser.
- In the read-back check it had the fewest errors of all candidates: Hindi WER 1.3% (4 voices, 232 words); English 0 errors in 220 words.
- Output is 44.1 kHz. Its card lists `<laugh>`, `<breath>` and `<sigh>` tags. Through sherpa-onnx, `<laugh>` and `<breath>` (the two I tried) are not read out as words and each adds about 0.3 s. Whether that helps a teacher's warmth is for the listening test.
- Phone fit: 129 MB download, 145 MB on disk, about 450 MB peak RAM. Estimated phone RTF is 0.5–1.0 at 5 flow steps (see the speed assumption below). That is enough to stream sentence by sentence on most low-end phones, but it is borderline on the weakest chips, so it must be measured on the OPPO before committing (see "Open questions").
- Licence: BigScience **OpenRAIL-M** for the weights. Commercial use and redistribution are allowed, but use restrictions apply (owner decision 2).

**Fallback: the current Android system voice (`Speaker.kt` as it is today).** Use it when the voice files are not downloaded or fail the sha256 check, when the engine fails to load, when the phone has too little RAM, or when a one-off warm-up shows the phone is too slow (RTF > 1).

**If the listening test rejects Supertonic:**

- **Kokoro v1.0** is likely the most expressive of the small models: it has the most pitch movement, and its English is well regarded. But on this phone it is too heavy, by these numbers:
  - Mac 2-thread RTF is 0.53 (int8) or 0.35 (fp32), which estimates to 2.7–5.3 or 1.7–3.5 on the phone. That is slower than real time.
  - Peak RAM is 0.74–0.90 GB, on top of the 0.5 GB offline LLM.
  - Its Hindi also needs a phonemizer that sherpa-onnx 2.x no longer ships.

  It could become a "high-end phone" tier later, but not the default.
- **Piper hi_IN rohan (fp32)** is the light, fast option: 63 MB, RTF about 0.2–0.4 on the phone, and 0 recogniser errors. But it is Hindi only, has one male voice, sounds like VITS read speech, and also needs a Hindi phonemizer. For English it would be paired with the Piper VCTK Indian speakers. That is more engineering for a probably less natural result.

## Candidates measured

Setup:

- Machine: Apple M5 (10 cores). Software: sherpa-onnx 2.0.4 Python wheel (the same version as the app's aar), CPU provider.
- RTF is synthesis time divided by audio length, summed over all 10 sentences and all voices tested.
- RAM is macOS peak RSS for loading the model and reading one long sentence. It includes about 40 MB of Python.
- **Estimated phone RTF** is the Mac 2-thread RTF × 5 (optimistic: Cortex-A73/A75 big cores, e.g. Snapdragon 680 or Helio G85) to × 10 (pessimistic: A55 cores or thermal throttling). Going by published Geekbench 6 single-core scores, an M5 core is roughly 8–10× faster than those chips. The 4–8× rule of thumb is for M1-class cores, and the M5 is faster.
- Smooth sentence-by-sentence streaming needs a phone RTF below about 0.7. Time to first sound is about RTF × the length of the first sentence.

| Model (voices tested) | Licence | Download | On disk (files needed) | Peak RAM | RTF Mac 1 / 2 threads | Est. phone RTF (2 thr) | Hindi WER / CER, s1–4 | English WER, s1–4 | Pitch movement (F0 sd, semitones) | Needs a phonemizer in the app? | Notes |
|---|---|---|---|---|---|---|---|---|---|---|---|
| **Supertonic 3 int8, 8 steps** (F1, F2, M1, M2) | [OpenRAIL-M](https://huggingface.co/Supertone/supertonic-3/blob/main/LICENSE) weights; MIT code | 128.8 MB | 144.7 MB (7 files) | 452 MB | 0.293 / 0.158 | **0.8–1.6** | **1.3% / 0.7%** | **0.0%** | hi 1.9–3.2, en 2.4–3.9 | **No** (reads characters) | 44.1 kHz; 10 voices; the same voice in hi and en; expression tags |
| Supertonic 3 int8, 5 steps (same voices) | same | same | same | ~450 MB | 0.188 / 0.101 | **0.5–1.0** | 2.2% / 1.1% | 0.0% | hi 2.6–3.8, en 2.7–4.4 | No | The phone setting I suggest; 4 steps: Mac RTF 0.083 (phone 0.4–0.8); 3 steps clearly worse (Hindi WER 7–12%) |
| Kokoro v1.0 int8 (hf_alpha, hf_beta, hm_omega, hm_psi; English also af_heart, bf_emma) | [Apache-2.0](https://huggingface.co/hexgrad/Kokoro-82M) | 132.4 MB | ~128 MB (model 114 + 4–6 voices at 0.5 MB each + English lexicon 6 + English number FST 5) | 736 MB | 0.618 / 0.534 | 2.7–5.3 | 3.0% / 1.2% | 2.3% | **hi 3.8–4.1**, en 2.5–4.0 | **Yes for Hindi** (espeak-style IPA); English uses the bundled lexicon | 24 kHz; int8 is slower than fp32 on this CPU; all Hindi voices stumble on "शाबाश!" |
| Kokoro v1.0 fp32 (hf_alpha, hm_omega) | Apache-2.0 | 349.9 MB | ~340 MB | 902 MB | 0.593 / 0.348 | 1.7–3.5 | 1.7% / 1.4% | 2.7% | hi 3.5–4.2 | Yes for Hindi | Quality reference for the int8 build |
| Piper hi_IN rohan medium, fp32 | Piper [MIT](https://huggingface.co/rhasspy/piper-voices); data [IIT Madras Indic TTS EULA](https://www.iitm.ac.in/donlab/indictts/downloads/license.pdf) | 67.2 MB (fp16 build 35.9 MB, not tested) | 63 MB | 324 MB | 0.059 / 0.036 | **0.18–0.36** | **0.0% / 0.0%** | n/a | 3.2 | **Yes** | Hindi only; 1 male voice; 22 kHz |
| Piper hi_IN rohan medium, int8 | same | 21.1 MB | 18 MB | 226 MB | 0.123 / 0.122 | 0.6–1.2 | 6.9% / 2.8% | n/a | 3.4 | Yes | int8 is slower **and** less accurate here; do not use |
| Piper en_GB VCTK medium, Indian speakers p248 (F), p251 (M), p376 (M) | Piper MIT; data [CC BY 4.0](https://datashare.ed.ac.uk/handle/10283/3443) | 80.5 MB (int8 23.4) | 77 MB | 312 MB | 0.050 / 0.033 | 0.17–0.33 | n/a | 0.6% | 1.7–2.9 | Yes (English) | The only shippable Indian-accented English voices found; studio read speech |
| *Mac `say` Lekha / Rishi (reference only)* | Apple, not shippable | – | – | – | – | – | 5.2% / 2.8% | 0.0% (Rishi) | 2.1–2.8 | – | A "robotic system voice" baseline |

How to read the proxy columns:

- **WER / CER**: each Hindi clip is transcribed by the app's own recogniser (indic-lekhan 640 ms int8, Hindi joiner). English clips are transcribed by NeMo Parakeet TDT-CTC 110M int8 (CC BY 4.0) through sherpa-onnx. Before scoring, punctuation and the language tag are removed, nukta is stripped and chandrabindu is mapped to anusvara.
  - Sentence 5 (the "3/4" sentence) is left out and reported below.
  - Each voice has only 58 Hindi words, so one word is 1.7%. Differences of 1–2 words are noise.
  - "शाबाश" coming back as "शाभाष" happens for Supertonic and the Mac voice alike. It is probably the recogniser's spelling, not the voice.
  - Low WER means the words are clear and pronounced right. It says nothing about warmth.
- **Pitch movement**: the standard deviation of F0 in semitones over voiced frames (median of 5 sentences). This is a crude proxy for "flat versus expressive". The Mac system voices come out lowest (2.1–2.8) and Kokoro highest (3.5–4.2). Supertonic's M2 voice is flat (1.9), so avoid it; F2 and M1 (3.2) are the livelier Supertonic voices. More movement is not automatically better, so trust the ears.

Every model misread **"3/4"**:

- Supertonic said "three four", even inside a Hindi sentence ("थ्री फोर").
- The espeak-based models (Kokoro, Piper) said "three slash four" or "तीन स्लैश चार".
- Supertonic also garbled Hindi digits: "मेरे पास 25 आम हैं" came back as nonsense.

Spelled out ("तीन बटा चार", "पच्चीस") everything is read correctly. **Whatever engine is used, `Speaker` needs a small normaliser for fractions, digits and units, per language, before synthesis.**

## Important: sherpa-onnx 2.x has no espeak-ng any more

The sherpa-onnx 2.0.0 changelog says: "Remove espeak-ng and piper-phonemize" (#4055). espeak-ng is GPL-3.0. The app's aar is 2.0.4.

- **Piper** voices and **Kokoro's Hindi** voices need the app to supply IPA phonemes (`GenerationConfig.phonemeCodepoints`) or a word lexicon file. Fed plain Hindi text, Piper in sherpa-onnx 2.0.4 produced no audio at all: "phoneme_codepoints is empty, no lexicon, and no frontend available". Kokoro skips any word missing from its lexicon, which would be every Hindi word.
- For this test I made the phonemes on the Mac with espeak-ng (the `piper-phonemize-cross` wheel). That is fine for an evaluation, but it cannot ship in a closed-source app without GPL obligations.
- Shipping Kokoro or Piper for Hindi would need one of three things:
  - (a) a large Hindi word-to-IPA lexicon generated offline, plus a rule-based fallback for unknown words written in Kotlin;
  - (b) a hand-written Kotlin Devanagari-to-IPA converter with schwa deletion;
  - (c) bundling espeak-ng, which is a GPL decision for the owner.
- Kokoro's English uses the bundled lexicon. It silently **skips** words that are not in it ("That's" was dropped until I added it to a small extra lexicon), so it also needs the English number/symbol FST and an unknown-word fallback.
- **Supertonic avoids all of this.**

## Not measured, but worth knowing

- **Indic Tiny TTS** (sulabhkatiyar). There is a [Hindi model](https://huggingface.co/sulabhkatiyar/indic-tiny-tts-hindi) and an [Indian English model](https://huggingface.co/sulabhkatiyar/indic-tiny-tts-english), each with a female and a male voice.
  - Licence: weights CC BY 4.0, code MIT. Trained on AI4Bharat Rasa (Hindi) and LIMMITS/SYSPIN (English).
  - Matcha + Vocos, 22.5M parameters, ONNX about 88 MB per language. The 54 MB vocoder is shared, so Hindi plus English is about 125 MB.
  - Its card reports 1.6% CER on FLORES Hindi (Kokoro on the same test: 1.56%) and 38× faster than real time on one M1 thread. That would be the best phone fit of all.
  - I downloaded it, but **running its Python text front end (third-party code) was blocked by this session's permission mode, so there are no samples from it here**. The card's own clips are on its Hugging Face page.
  - It is not a sherpa-onnx format (three separate graphs plus its own Hindi G2P and normaliser in Python), so shipping it means porting that front end to Kotlin and calling ONNX Runtime directly.
  - It is a one-person project published Oct–Dec 2026.
  - Worth a listen, and an approved run, if Supertonic is too slow on the OPPO.
- **AI4Bharat Indic-TTS** (FastPitch + HiFi-GAN, 65.6M, code MIT, IIT Madras data EULA). A third-party test shows it with good CER (1.3–3.2%). It runs on PyTorch/Coqui with no sherpa-onnx path, so it would need an ONNX export. Not tested.

## Excluded or too heavy

| Model | Why not | Numbers |
|---|---|---|
| Facebook MMS `vits-mms-hin` | CC BY-NC 4.0 (non-commercial) | 29M params; third-party CER 3.8–9% |
| Piper hi_IN **pratham**, **priyamvada** | Dataset licence CC BY-NC-SA 4.0 (non-commercial); not downloaded | 63 MB each |
| Piper en_US **l2arctic** (has Hindi-L1 English speakers) | L2-ARCTIC is CC BY-NC 4.0 | – |
| Kokoro v1.1-zh (sherpa `kokoro-multi-lang-v1_1`) | No Hindi voices: 103 voices, Chinese plus 3 English | 147 MB int8 |
| Matcha Hindi | None exists in sherpa-onnx releases (only en, zh, zh-en, fa-en) | – |
| AI4Bharat **Indic Parler-TTS** | Apache-2.0 but account-gated on Hugging Face; not downloaded. Too heavy | 0.94B params, 3.75 GB fp32; a third-party test puts it about 110× slower than Indic Tiny on a T4 GPU, i.e. RTF ≈ 1.8 **on a GPU** |
| AI4Bharat **IndicF5** | MIT but account-gated; not downloaded. Needs a reference voice clip. Too heavy | 1.4 GB weights; RTF ≈ 2.7 on a T4 GPU (same source) |
| `5ivatej/hindi-tts-190M` (IndicF5 distilled) | Flow-matching DiT plus vocoder; too heavy for this phone | 816 MB repo |
| Svara-TTS v1 | Apache-2.0, but a 3B LLM plus codec | 13.2 GB bf16 |
| Chatterbox Multilingual V3 (Resemble) | MIT, has Hindi, but 0.5B autoregressive with no sherpa path | multi-GB |
| KittenTTS 2 | 1.7B; Stellon licence: free only under US$1M revenue/funding, registration required | 8 GB repo |
| OmniVoice (k2-fsa) | Weights CC BY-NC | 3.3 GB |
| Qwen3-TTS | No Hindi (10 languages) | 0.6–1.7B |
| SYSPIN Hindi VITS | CC BY 4.0, but TorchScript only, and the worst third-party CER (5.6–11.8%) | 333 MB |

## Wiring it behind Speaker.kt

Keep the public surface of `Speaker` (`speak`, `speakMore`, `stop`, `speaking`, `word`, `rate`, `synthesize`, `available`) and put an engine seam under it, the same pattern as `AsrEngine`/`SherpaEngine`:

```
interface VoiceEngine { fun speak(...); fun speakMore(...); fun stop(); ... }
SystemVoice   = today's TextToSpeech code (fallback, unchanged)
NeuralVoice   = sherpa-onnx OfflineTts + AudioTrack (src/sherpa, built only with the dependency)
```

**Load** once, off the main thread, after the files pass their sha256 check:

```kotlin
val dir = File(filesDir, "tts/supertonic3")
val tts = OfflineTts(assetManager = null, config = OfflineTtsConfig(
    model = OfflineTtsModelConfig(
        supertonic = OfflineTtsSupertonicModelConfig(
            durationPredictor = "$dir/duration_predictor.int8.onnx", textEncoder = "$dir/text_encoder.int8.onnx",
            vectorEstimator = "$dir/vector_estimator.int8.onnx", vocoder = "$dir/vocoder.int8.onnx",
            ttsJson = "$dir/tts.json", unicodeIndexer = "$dir/unicode_indexer.bin", voiceStyle = "$dir/voice.bin"),
        numThreads = 2, provider = "cpu"),
    maxNumSentences = 1))
```

**Speak** one sentence at a time:

1. `clean()`.
2. Then a new `normalize(text, lang)`: fractions ("3/4" → "तीन बटा चार" / "three quarters"), digits to words (Hindi number words), %, °, units.
3. Then the existing sentence split (`brief` regex). Cut a long first sentence at its first comma so the first sound comes sooner.
4. Split runs by script (Devanagari → `hi`, Latin → `en`) so Hinglish works.

Per run:

```kotlin
val cfg = GenerationConfig(sid = voiceSid, speed = rate, numSteps = steps, extra = mapOf("lang" to lang))
val audio = tts.generateWithConfigAndCallback(text, cfg) { chunk -> if (stopped) 0 else 1 }
```

Then:

- Write `audio.samples` (float, 44 100 Hz mono) to an `AudioTrack` (`ENCODING_PCM_FLOAT`, `MODE_STREAM`).
- A producer coroutine synthesizes sentence n+1 while sentence n plays, with a queue of 1–2. That is exactly the `speakMore` streaming the chat already does.
- `stop()`: set the flag (the callback returns 0), then `pause()` and `flush()` the track.
- `synthesize(text, lang, file)` becomes `audio.save(file.path)`.

**Steps and fallback:**

- After download, run a 1-sentence warm-up and store the device's RTF.
- Use 8 steps if RTF@8 < 0.5, 5 steps if RTF@5 < 0.8, 4 steps if < 1.0. Otherwise keep the system voice.
- Never switch voices in the middle of an answer.
- Also fall back to the system voice on load errors, a sha256 mismatch, or `ActivityManager.MemoryInfo.lowMemory`.

**CPU and RAM next to the offline LLM:**

- With offline mode on, the LLM decodes while TTS speaks. On a 4-core-class phone they compete.
- Keep TTS at 2 threads and measure the LLM's tokens/s with TTS running.
- Release the `OfflineTts` (about 450 MB) when the chat screen is left or on `onTrimMemory`.

**Word timing (karaoke) and mouth movement:**

- sherpa-onnx gives **no** word or phoneme timestamps for TTS. `GeneratedAudio` is only `samples` plus `sampleRate`, and the callback gives sample chunks per sentence. Sentence boundaries are therefore exact. Word times inside a sentence must be estimated:
  1. Split the sentence's duration over its words in proportion to a weight: akshara count for Devanagari (consonant clusters plus vowel signs), letters or syllables for English.
  2. Snap boundaries after commas to silent gaps found in the samples (RMS below about −40 dBFS for more than 120 ms).
  3. Drive `word` from `AudioTrack.getPlaybackHeadPosition()`.

  Expect about ±100–150 ms, which is fine for a highlight.
- **Mouth**: take RMS per 20 ms frame of the same samples, smooth it with a fast attack and a slower release, and map it to mouth opening 0..1. This is exact and cheap.
- The aar also has a `ForcedAligner` class (sherpa-onnx 2.x) that could give exact word times, but it needs a Hindi acoustic model and lexicon. Not evaluated; not needed for a highlight.

## Getting the model onto the phone

Download on first use, like `model_manifest.json` and `asr_manifest.json`: a new `tts_manifest.json` with name, pinned URL, sha256 and size. Prefer Wi-Fi, keep the system voice until it is ready, and store it under `filesDir` (no backup).

- At 145 MB it is too big to put in the APK, which already carries the native libraries.
- sherpa-onnx publishes the model only as a `tar.bz2` on GitHub (`tts-models` release; sha256 of the archive is `82fa96f91c4ef8abaae3a14a3f4153facf88bed821d1f7331cec2700f432c427`, 128 774 318 bytes). The app's downloader fetches single files, so mirror the 7 files, with the licence text, into the project's own Hugging Face repo at a pinned commit, as was done for the LLM.
- A Play Asset Delivery on-demand pack would also work, but only for Play installs, not sideloaded demo APKs.

| File | sha256 | Bytes |
|---|---|---|
| duration_predictor.int8.onnx | c3eb91414d5ff8a7a239b7fe9e34e7e2bf8a8140d8375ffb14718b1c639325db | 3 700 147 |
| text_encoder.int8.onnx | c7befd5ea8c3119769e8a6c1486c4edc6a3bc8365c67621c881bbb774b9902ff | 36 416 150 |
| vector_estimator.int8.onnx | 20cd86fa5c6effedfda0e7cffe5b0569ca401c440a0c3a1d72bf39286c0db3fd | 78 400 833 |
| vocoder.int8.onnx | e923d60f53f95eb1ce235f1dc33ec56d9c057823c96fa6f8acf98f32b0da6152 | 25 991 073 |
| tts.json | 42078d3aef1cd43ab43021f3c54f47d2d75ceb4e75f627f118890128b06a0d09 | 8 253 |
| unicode_indexer.bin | 8402ca48e5189a8950138580b0fff64db6f072f24ac07cd54ba8b2fbb9883b30 | 262 144 |
| voice.bin (10 voices) | 67d5209b0ee8ce6c74105ffbe12fe6a7628aea3b4ba2fcb308a4a67938a93ce8 | 517 168 |

Supertone's own repository (`Supertone/supertonic-3`, commit 3cadd1e) has the fp32 graphs: vector estimator 257 MB, vocoder 101 MB, about 400 MB in total. They are not in sherpa's file layout. The int8 build was not compared with fp32 by ear.

## Open questions for the owner

1. **Listen** (index.html, blind mode) and pick the engine and the voice (gender, F1–F5 / M1–M5). The page's "Copy my ratings" gives a summary to paste back.
2. **Supertonic licence (OpenRAIL-M)**: commercial use and redistribution are allowed. But the use restrictions in Attachment A must be passed on to users (app terms), and a copy of the licence must ship. One restriction is to disclose that content is machine-generated; an AI tutor that says it is an AI meets that. Another is no exploitation or harm of minors. I am not a lawyer; please have this checked once.
3. **English accent**: Supertonic's voices are not Indian-accented, so the A/B will tell. If an Indian accent is a must, the options are:
   - Piper VCTK Indian speakers: lighter, read-speech quality, needs an English phonemizer.
   - Kokoro's Hindi voices reading English: too heavy for this phone.
   - A custom Supertonic voice made with Supertone's paid Voice Builder from a consenting Indian teacher's recording. That costs money and needs the speaker's consent.
4. **Download size**: 129 MB extra (on top of the 508 MB LLM and 29 MB ASR).
5. **GPL**: only if Kokoro or Piper is chosen. Do not bundle espeak-ng without deciding that the app may be GPL. A self-made Hindi phonemizer is the alternative.
6. **Measure on the OPPO before building** (about 15 minutes): the v2.0.4 release has `sherpa-onnx-v2.0.4-android.tar.bz2` with arm64 command-line tools. Push the offline-TTS tool and the 7 files with `adb` and time sentence 3 at 2 threads with 5 and 8 steps, with and without the LLM running. If RTF@5 is above 1 there, Supertonic is not the default for this phone class. Then the next things to listen to are Indic Tiny (needs an approved run) and Piper (needs a phonemizer).
7. **IIT Madras data notice** (only if Piper rohan is used): keep the "COPYRIGHT 2016 TTS Consortium, TDIL, MeitY … IIT Madras. ALL RIGHTS RESERVED" notice. The EULA also says third parties may not resell or reverse-engineer the derivative.

## How the samples were made

- Ten sentences: five Hindi, a teacher speaking to a 10-year-old (a question, "शाबाश! बिल्कुल सही।", a gentle correction, "3/4", "प्रकाश संश्लेषण"), and five Indian-English.
- All sherpa-onnx models were run at speed 1.0.
- Piper used its model-card noise settings: rohan 0.5 / 0.333, VCTK 0.333 / 0.333.
- Kokoro Hindi used espeak-ng phonemes mapped the way Kokoro's own G2P (misaki) does. Kokoro English used sherpa's lexicon plus the English number FST.
- Supertonic was run with `extra["lang"]` = `hi` or `en`.
- The Mac `say` voices are there only as a "system voice" reference.
- Scripts and raw WAVs are in the session scratchpad (`/private/tmp/claude-501/s/497509584691/scratchpad/tts/`). That folder is temporary and may be cleared.
