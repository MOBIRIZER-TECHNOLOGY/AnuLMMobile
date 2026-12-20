# Can AnuLM itself hear and speak, instead of IndicConformer and Kokoro? (20 Dec 2026)

Pawan (20 Dec): "जैसे हम कोकोरो यूज कर रहे हैं, और स्पीच टू टेक्स्ट के लिए कर रहे हैं … अपना भी तो मल्टी मॉडल है ना,
तो सेम को रिट्रेन कर दे, तो क्या दिक्कत है?"

## Short answer

- **Hearing (speech to text): yes, it can be done, and it is worth doing later.** AnuLM-Omni already has an ear: a
  Whisper-small encoder feeds the language model. Trained more on Hindi speech, as a separate switchable adapter, it
  could replace the separate ear and save about 140 MB and a second model in memory. Three things limit it today:
  accuracy (44.5% Hindi word errors), speed (a 400M decoder writes text token by token), and the risk that training
  it to hear harms the reasoning and tool scores v23 just gained.
- **Speaking (text to speech): no, not on this phone for now.** AnuLM can only write text; it has no way to make
  sound. Teaching it to speak means a new output (audio codec tokens), a codec decoder on the phone, and hundreds of
  hours of one speaker's Hindi and English. Even then it would be slower than Kokoro, which is already too slow on the
  OPPO (2.4–3.5 s to make 1 s of speech).
- **Recommendation:** keep IndicConformer and Kokoro for the demo and launch, as decided ("सिर्फ़ एलएलएम अपना हो").
  On the PC, try a Hindi **ear adapter** for AnuLM (like the v23 tools adapter), and switch to it only if it beats
  IndicConformer (11.9% word errors on FLEURS Hindi) on the same test set at a similar speed. Do not train AnuLM to speak.

## What AnuLM-Omni is today (v23, `anulm.json`)

| part | what it is | on the OPPO |
|---|---|---|
| text decoder | ~400M parameters, vocabulary 32,768, context 1,024, mixed int8/int4 | 15–18 tokens/s |
| audio encoder | Whisper-small encoder, int8, up to 30 s (3,000 mel frames) | ~2.3 s on first use, ~0.2 s after |
| image encoder | SigLIP-B/16, 224 px, int8 | |
| adapter | LoRA r=32 on attention, switched on per call (tools, multi-step) | |

It takes text, sound and pictures **in**, and gives only **text out**.

## 1. Hearing: AnuLM's own ear against a separate ear

| | AnuLM's own ear (today) | indic-lekhan (in the app today) | IndicConformer (being measured) |
|---|---|---|---|
| Hindi word errors | 44.5% (PRODUCTION.md, another set) | 23.6% (FLEURS Hindi dev) | **11.9%** (same clips; docs/HINDI_EAR_EVAL.md) |
| speed on the OPPO, 2–4 s clip | encoder 0.2–2.3 s + decoding 0.5–1.6 s | ~0.25 s | 0.2–0.6 s |
| extra size | 0 (already in the 508 MB) | 28 MB | 137 MB |
| licence | ours | CC BY 4.0 | Apache-2.0 / MIT |

**Why AnuLM hears Hindi badly now:** its audio training was mostly English and question-answering, not Hindi
transcription. A dedicated ear is trained on thousands of hours of only that task.

**What retraining would take**
- **Data:** open Hindi speech with transcripts, for example IndicVoices, Kathbath, Shrutilipi and FLEURS (each
  licence to be checked before use), plus children's voices, which no open set covers well. That means a few
  hundred to a few thousand hours.
- **How:** a separate LoRA "ear" adapter (the app already switches an adapter per call), trained only on
  transcription. The tools and reasoning weights stay untouched, so v23's scores cannot drop. The adapter is a
  few MB.
- **The speed limit stays:** the model writes the text one token at a time, at 15–18 tokens/s on this phone, so a
  10-word Hindi question (~15–20 tokens) takes ~1 s after the encoder. IndicConformer gives the whole line in one
  pass (CTC). For the live tutor, ~1 s more per question is noticeable but acceptable.
- **PC cost:** a few GPU-days per try. The test set must be the same one used for the separate ears.

**Gain:** one model for everything, ~140 MB less to download, no second model in memory (useful on a 4 GB phone).

## 2. Speaking: why AnuLM should not make the voice

1. **No way to make sound.** Speech would need new output tokens from an audio codec (for example Mimi at
   12.5 frames/s × 8 codebooks, SNAC at ~84 tokens/s). They would need to be added to the vocabulary and trained,
   plus a codec decoder on the phone to turn tokens into sound.
2. **Too slow on this phone.** One second of speech is 50–100 codec tokens. At 15–18 tokens/s, AnuLM would take
   3–6 s per second of speech, at best as slow as Kokoro (2.4–3.5 s) and usually slower. Meanwhile it could not
   write the next answer.
3. **Quality needs size and data.** Speech from a language model sounds natural at 0.5–3 billion parameters and
   tens of thousands of hours (OuteTTS, Llasa, Orpheus). A 400M model sharing its capacity with maths and tools
   would sound worse than Kokoro's 82M model, which does only this.
4. **It would harm what works.** Training the same weights on audio output pulls them away from reasoning and
   tools; an adapter helps less here, because speaking needs the new vocabulary and output layer.

**If "अपनी आवाज़" (our own voice) matters later:** train our own small voice model of Kokoro's kind (StyleTTS2,
~80M, open recipe). Record one Hindi/English voice artist for ~10–20 hours with a signed release. It would be a
separate model, but ours, and as fast as Kokoro.

## 3. The plan

| when | ear | voice |
|---|---|---|
| demo (now) | IndicConformer (half the errors of indic-lekhan) | Kokoro (hf_alpha), phone voice as fallback |
| next month (PC) | AnuLM Hindi ear adapter, tested on the same set as IndicConformer | Kokoro; look at a faster voice for long answers |
| later | switch to AnuLM's ear if it wins | our own StyleTTS2 voice, if a recorded voice is wanted |
