# v23 on the OPPO, by voice, with अनु's own voice (20 Dec 2026)

Pawan (20 Dec): "B23 डाल दो"; earlier: "लेटेस्ट मॉडल को हम लोग डाल करके … वॉइस पे लगवा के चेक करवाओ".

- **Model:** v23 from Hugging Face `toonist/AnuLM-Omni-400M/v23` (anulm.pte sha256 `393dc5bf…7d3c`, same as the LFS
  record), copied to the OPPO's `Android/data/ai.anulm.mobile/files/`. It loads in 4.7 s (484 MB). v17 is kept on the
  Mac; the app's download manifest still names v17.
- **How:** spoken questions made on the Mac (Kokoro `hf_beta` for Hindi, `bf_emma` for English, 16 kHz), played
  into the hands-free tutor with the new debug run `adb shell am start … --es voiceq <file.wav>`: ear → v23 → अनु's
  voice (Kokoro `hf_alpha`), in the chat on screen, logged as `VOICEQ`.

| question (spoken) | ear heard | heard in | answer ready | answer |
|---|---|---|---|---|
| पौधे अपना भोजन कैसे बनाते हैं? | पौधे अपना भोजन कैसे बनाते हैं (Hindi ear, exact) | 0.46 s | 5.4 s | From the book, but the wrong passage ("सभी सजीवों में … भोजन, पानी और हवा चाहिए") |
| मेरे पास बारह आम थे, मैंने पाँच खा लिए, कितने बचे? | … मैंने पाँच **खाली** कितने बचे | 0.63 s | 4.4 s | "यह मुझे नहीं पता।" (the misheard word broke the sum) |
| What does a magnet attract? | what does a magnet **trac** (the model's own ear) | 4.5 s | 8.7 s | A made-up "magnetic trac" (marked "Not sure · model's guess") |

**Voice:** Kokoro made each sentence in 2.3–3× its length: a 3.2 s first sentence took 7.5 s, so the first sound
came about 13 s after the question. Now a long first sentence (and a piece added when nothing is left to say) is cut
at its first comma or after 6 words, so the first sound comes after the first few words (`VoiceText.quickStart`);
repeated lines play from the kept sentences at once.

**What to do next**
1. The ear: both mistakes were in the ear, not v23. IndicConformer (Pawan's open-model list) is being measured against
   indic-lekhan; for English, a separate open ear (Whisper base) instead of the model's own.
2. Book search picked a weak passage for "कैसे बनाते हैं" (meaning search is off on this phone: keyword only).
3. Kokoro on this phone is slow for a live talk; the phone's voice is quicker. Pawan's choice stands (अनु's own voice);
   the phone's voice is one tap away in Settings.

## Again with the new Hindi ear (IndicConformer, 81cd399)

| question (spoken) | ear heard | answer |
|---|---|---|
| मेरे पास बारह आम थे, मैंने पाँच खा लिए, कितने बचे? | मेरे पास बारह आम थे मैंने पांच खा लिए कितने बचे (exact) | "दस" (wrong: 7) |

The ear is right now; the sum is the model's. Typed, the same question gives "दस" on v23 and on v17 (with digits:
"यह मुझे नहीं पता।"), while the English one is right on v23 through the calculator step ("12 - 5 = 7"; v17: 60).
So it is not a v23 regression: Hindi word problems do not reach the calculator step. Point for the PC.
