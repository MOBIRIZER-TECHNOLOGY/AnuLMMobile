# अनु's own voice: Kokoro v1.0 (hf_alpha)

20 Dec 2026. Pawan picked Kokoro v1.0 from the samples ("कोकोरो V1 मुझे सही लग रहा है"), the female voice, for Hindi
and English ("अभी लगा दो ना दोनों में, बाद में देख लेंगे"). The phone's voice stays as the fallback and as a choice.

## What the app does

- **Settings → अनु की आवाज़ और जवाब → किसकी आवाज़:** 🌸 अनु (Kokoro `hf_alpha`, speaker 31, the default),
  🌼 अनु 2 (`hf_beta`, 32), 📱 फ़ोन की (the phone's own voice, as before). Tapping one says a short line in it.
- `Speaker.kt` uses अनु's voice (`NeuralSpeech.kt`) once its files are on the phone and loaded (about 3 s, in the
  background); until then, if loading fails, or with "फ़ोन की", the phone's voice reads, as before.
- Text → sound: `VoiceText.kt` splits an answer into sentences, says numbers as words (35 → पैंतीस, 3/4 → तीन बटा
  चार, 2.5 → दो दशमलव पाँच), and turns each word into phonemes: Hindi by `HindiG2p.kt` (rules: schwa deletion,
  nukta, anusvara by place, ज्ञ, stress), English by Kokoro's own UK lexicon (`lexicon-gb-en.txt`; the US one before 22 Dec 2026 still reads until the UK one is in), unknown English words
  letter by letter. sherpa-onnx 2.x has no espeak, so the app gives Kokoro the phonemes itself.
- `HindiG2p` agrees with espeak's Hindi (what Kokoro was trained on) on **422 of the 500** most common words in the
  class 6 packs; most of the rest are espeak's own oddities (कहते → kʌhəteː) or stress marks.
- One thread makes the sentences in order, another plays them, so the next is made while one plays. Every sentence
  made is kept (40 MB, oldest dropped first), so repeated lines ("शाबाश! बिल्कुल सही।") play at once next time.
- The highlighted word is estimated from each word's length (Kokoro gives no timings).

## Speed on the OPPO CPH2681 (MT6835, 2×A76 + 6×A55, sold as 4 GB)

Measured with `adb shell am start … --es ttsbench 2,4` (DevTools.ttsBench) and in the app (`adb logcat -s AnuVoice`).
RTF = time to make the sound ÷ length of the sound; below 1 is faster than speech.

| | int8 model (114 MB), used | fp32 model (326 MB), tried |
|---|---|---|
| RTF, 1 / 2 / 4 / 6 threads | 2.7–3.4 / 2.4–3.5 / 2.5–3.4 / 2.7–3.9 | – / – / 1.9–2.9 / – |
| In the app, 2 threads | 4.8 s for 1.4 s of speech, 6.2 s for 2.4 s | |
| Load | about 3 s | |
| Memory (app without the LLM) | 420–540 MB | 910–930 MB |

**So Kokoro is about 3× slower than speech on this phone.** An answer starts 4–6 s after it is asked to speak, and a
long answer pauses between sentences. Kept sentences play at once. More threads do not help (the two fast cores are
the limit). This matches the estimate in `VOICE_TTS_EVAL.md` (2.7–5.3). The fp32 model is only about 25% faster,
still slower than speech, and takes twice the memory, so the app uses int8.

## Size and licence

- Files, not in the APK: model.int8.onnx 114.2 MB, voices.bin 28.2 MB, lexicon-gb-en.txt 6.4 MB, tokens.txt 1 KB:
  **148 MB** on the phone (the download, `kokoro-int8-multi-lang-v1_0.tar.bz2`, is 132 MB).
- Where: `/sdcard/Android/data/ai.anulm.mobile/files/tts/kokoro/`. The app downloads them
  (`assets/kokoro_manifest.json`, since 20 Dec) from their public source, `csukuangfj/kokoro-int8-multi-lang-v1_0` on Hugging Face
  at commit 57adb37: the same files, byte for byte, as the ones tested on the OPPO. No upload of our own is needed.
- Licence: **Apache-2.0** (Kokoro-82M weights and the sherpa-onnx export; the lexicon comes with the export).
  Commercial use and redistribution are allowed; keep the licence text and the notice.

## Open points

1. Speed: fp32 does not fix it (above). Supertonic (estimated RTF 0.5–1.0) is the other choice that could stream
   sentence by sentence on this phone; Kokoro could stay for phones and tablets with faster chips.
   Since 21 Dec (Pawan) the default voice is "ऑटो" (`Profile.VOICE_AUTO`, `AutoVoice.kt`): when अनु's voice first loads, a
   short test sentence times it (`NeuralSpeech.measure`), and every new sentence she makes after that updates the figure.
   At a ratio of 1 or below she reads; above it the phone's own offline voice reads, which starts at once. The OPPO measured
   2.60 (phone's voice). A voice picked by hand in Settings is always used. `docs/VOICE_AUTO.md` (`tools/e2e/voice.py`)
   has all three voices side by side: Kokoro 2.7–2.8, the phone's voice 0.17–0.18, and how well the ears hear each.
2. Memory with the LLM loaded: the voice adds 300–400 MB on a 3.5 GB phone; not yet measured together.
3. ~~Host the voice files~~ Done 20 Dec: downloaded from their public source.
