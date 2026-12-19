# AI-first AnuLM: plan and build status

> The agreed plan is now Pawan's plan doc "AnuLM Study App — पूरा Plan (19 Dec 2026)", copied as phases into
> docs/MAC_TODO.md. Where this page differs, the plan doc wins: work goes Phase 1 → 2 → 3 with gates, and this page's
> build order (§7) is kept only as the record of what was built on 19 Dec before the plan arrived.

Pawan, on the call on 19 Dec 2026 (07:26–07:41 IST), quoted by the coordinator session:
"ये प्लेन ऐप की तरह लग रहा है … हमें लगनी चाहिए ये एक फुल्ली एआई ऐप है", "कोई टॉकिंग एवटार टाइप का हो, जो कहीं साइड में कुछ बोले, कुछ इफेक्ट्स दिखे",
"वॉइस … रोबोटिक … एकदम क्लोज टू ह्यूमन … एक्सप्रेशन भी हो एज ए टीचर",
"सीधे स्कैन करे और … कॉन्टेक्स्ट में ऐड हो जाए", "फ्री स्टाइल में भी … कोई भी चैप्टर स्कैन करे और पढ़ना शुरू कर दे",
"पीडीएफ अटैच कर लें, जैसे … नोटबुक एलएम", "कैमरा सामने रखते ही ऑटोमेटिक … पेज पलटते जाए … यूनिक पेज",
"टैग कर देगा … कुछ यूटिलिटी … मॉक इंटरव्यू", "कॉन्टेक्स्ट यूजर को खुद देना होगा, क्योंकि हर का बुक अलग अलग होता है",
"सेव करना है तो आगे के लिए", "यूआई … जेनरिक … प्लस टू तक के भी बच्चे", "क्लास 6 के डेमो को भी उतना फोकस ना करे … यूजर को ही किताब चूज करवाना पड़े … कॉपीराइट से बच जाएंगे",
"क्लास 6 का … सीड डेटा में वो रख लो", "बुक … सर्च … टॉपिक्स … सर्च", "चैप्टर वाइज … टॉपिक वाइज … रिमाइंडर … आज इस पे डिस्कस करते हैं … एनिमेशन",
"एक दूसरे को शेयर कर लेंगे", "नोटबुक एलएम का कॉपी … फ्री में फोन में हो। क्या बोलते हो।"

## 1. "NotebookLM, free, on the phone": what I think

Yes, it is the right shape for this app, and it fixes our two biggest problems at once: we stop writing and maintaining a syllabus for 12 classes and
several boards, and we stop holding book text we have no right to ship. The child brings the book; the phone does the rest; nothing leaves the phone.

Where we can beat NotebookLM: it works with no internet and costs nothing; Hindi first, by voice; hands-free page scanning; made for a child (hints
before answers, small daily doses, अनु as a friend); the parent can see progress on the same phone.

Where we must be honest: our on-device model is small (400M). On 19 Dec v17 answered "45 आम, 18 बिके, कितने बचे?" with "45 / 18 = 2.5". So the
utilities must not depend on the model writing facts. They are built from the child's own pages by rules (find the key sentences, turn them into
fill-in and choice questions, ask viva questions from headings and definitions, judge a spoken answer by how much of the page's sentence it covers),
and the model only rephrases, always beside the page sentence it came from. When the answer is not in the child's pages अनु says so. A bigger
on-device model (PC side, qwen3 configs) makes every utility better without changing this design.

## 2. The AI feel: what the child should notice

| # | What | How (offline, honest) | Status |
|---|------|------------------------|--------|
| 1 | **अनु talks, at the side of the screen** | Drawn in code (no library): mouth moves with each spoken word (the voice reports words), a glow pulses while speaking, green ring while listening, a speech bubble with the word lit karaoke-style. Can be collapsed; stands still in Lite / "Remove animations". | building first |
| 2 | **अनु knows you** | Greets by name and time of day, remembers what you did last ("कल तुमने भिन्न पढ़ा था"), what is due for review, today's plan, said in अनु's voice once a day. Rules over the phone's own history, presented through अनु. | building first |
| 3 | Live thinking | "अनु सोच रहा है…" with the thinking face and dots while the model works (exists in chat; extend to every wait). | partly there |
| 4 | Reacts to answers | Cheer, "ओह, फिर कोशिश करो" face, spoken one-liners on right and wrong, varied so it does not repeat. | partly there (Learn) |
| 5 | Notices when stuck | Two wrong tries or a long pause: अनु says "चलो, इसे दूसरे तरीके से देखते हैं" and shows the hint or the other explanation (HintFirst + Learn's simpler bit). | next |
| 6 | Voice-first home | A big mic: "आज भिन्न समझाओ" opens that lesson or the topic search (the chat already routes spoken requests). | next |
| 7 | Better voice | Neural Hindi voice on the phone if an open one is good enough; system voice as fallback. Evaluation: docs/VOICE_TTS_EVAL.md. | research running |
| 8 | Camera conversation | Point at a copy or a book: अनु reads it and talks about it ("तीसरा सवाल लगभग सही है"). Copy check and page scan exist; joins the scanner below. | after the scanner |
| 9 | Teacher expressions | Moods tied to what is said (praise → cheer, question → think, correction → gentle), and a slower, warmer rate for explanations. | with 1 and 7 |

## 3. New shape of the app (information architecture)

```
Home
 ├─ अनु (talking, greets, today's line)            ← always there, collapsible
 ├─ अपनी किताब जोड़ो   [स्कैन करो] [PDF/फ़ोटो चुनो]  ← the main action
 ├─ आज का पाठ: one topic from your books ("चलो आज इस पे डिस्कस करते हैं")
 ├─ मेरी किताबें (your saved sources)  + "नमूना किताब: कक्षा 6" (our own packs, the seed)
 ├─ कुछ भी खोजो: a topic (from our open knowledge) or an open book (library)
 └─ tools: कॉपी जाँचो, पूछो, बोलकर पढ़ो
Source (a book, a chapter, notes, homework)
 └─ chapters (found automatically) → topics → utilities
Utilities (all work on any source):
 समझाओ · सारांश · क्विज़ · मॉक इंटरव्यू (viva) · फ़्लैशकार्ड (spaced review) · ज़रूरी सवाल · होमवर्क मदद (hint first) · बोलकर पढ़ो
```

* The class picker stays, as a level hint only (wording, how hard the questions are, how long a dose is), from Class 1 to 12.
* Our Class 6 packs stay: the sample book a new child can try at once, and the test fixtures for every utility.
* No screen is written per class. A screen gets a source (title, chapters, topics, pages, text pieces) and shows it.

### Source and utility in code

* `Source`: id, title, kind (scan, pdf, photos, sample pack), language, pages (text per page, page number), chapters (title, page range),
  pieces (searchable text with page number), tags (subject, likely class, key terms, language) found on the phone, saved or this session only.
* `Utility`: id, title, icon, `canRun(source)`, `run(source, chapter)`. New utilities plug in by adding one object to a list.
* Search is the existing PageText/BM25 code (plus meaning search when the embedder is on the phone).

## 4. Adding a book

* **PDF or photos**: the phone's own file picker (no storage permission), and "Open with / Share to AnuLM" from WhatsApp or Files, so
  children can pass PDFs to each other. Pages are drawn with Android's own PdfRenderer and read by the on-phone OCR (ML Kit, already in the app).
  A progress bar, a page limit per import (60 pages at first), a free-space check, and "Cancel".
* **Scanner (hands-free)**: the camera view stays open; when a page is in view, sharp and steady with enough text, it is taken by itself
  (a soft click and flash); the child turns pages and each new page is taken, the same page twice is skipped (OCR text similarity plus a
  small picture hash); a page counter and thumbnails; "हो गया". Needs CameraX and the CAMERA permission (see Needs Pawan).
* **What was read is shown**: page by page, with "फिर से लो" and "हटाओ".
* **Session first, save if asked**: a new source is used for this session; at the end, or any time, "इसे आगे के लिए सेव करें?"; only on yes it goes
  into मेरी किताबें. Unsaved sources are deleted when the session ends. Saved ones can be renamed and deleted.
* Privacy: pages and text stay in the app's private storage on this phone, never uploaded, never put in any pack we ship, not in backups.

## 5. Daily plan, chapter by chapter

* A book is split into chapters and topics; the child sees one chapter at a time.
* Progress is per topic (Mastery + Review, as now). We never say "your year's syllabus is done / not done".
* A small fixed dose a day: "आज: <topic>, 10 मिनट. चलो आज इस पे डिस्कस करते हैं", with the reminder already in the app (StudyReminder).
  Due reviews first (Review.kt, FSRS).
* An animation for today's topic where one exists (our Manim-style scenes), with अनु presenting it.
* The 🔥 day-streak chip on home should become a gentle "इस हफ़्ते 4 दिन" (no fear of losing a streak). Small change, next UI batch.

## 6. Finding things without a book

* **Topic search**: type or say a topic; अनु teaches it from our own on-device open knowledge (knowledge.json + our packs), then the same utilities.
* **Open books**: a catalog of openly licensed books (OpenStax, StoryWeaver CC BY, DIKSHA content marked CC, our own packs) to download once
  and keep offline, with the licence shown. The PC side prepares the catalog; the app needs a download from the internet for it.

## 7. Build order

1. Talking अनु + "अनु knows you" greeting on home (no new library). ← now
2. मेरी किताबें: add PDF / photos / shared PDF → pages → chapters → pieces; session vs saved; delete.
3. Utilities on a source: grounded ask (answers from the pages, page number shown), summary, quiz, mock interview (spoken). Class 6 sample as a source and as tests.
4. Home re-ordered around "अपनी किताब जोड़ो"; class picker as level hint.
5. Hands-free scanner (CameraX).
6. Neural voice behind Speaker (after the evaluation), mouth timing from it.
7. Stuck detection, voice-first home mic, camera conversation, gentle week counter.
8. Topic search and open library (with the PC's data).

## 8. Needs Pawan

* **CameraX library and the CAMERA permission** for the hands-free scanner (androidx, Apache-2.0, about 1 MB). Your words ask for exactly this,
  so I am building it; it is listed here because new permissions and libraries were to be shown to you.
* **Open library downloads** use the internet (the app already has INTERNET for the model). The research plan's "no network permission" rule
  and this cannot both hold; your call.
* **Neural voice model size**: a good Hindi voice may be 60–350 MB, downloaded once like the model. Numbers in docs/VOICE_TTS_EVAL.md.
