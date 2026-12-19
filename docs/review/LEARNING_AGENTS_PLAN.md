# Swipe feed, a tutor you can see thinking, subject and test agents, a learning profile (plan only, 19 Dec 2026)

Pawan, voice call of 19 Dec, about 1 am:
- "स्वाइप काइंड ही बना दो"
- "ऐसा ट्रेडिशनल ऐप ना लगे… फुल्ली एआई"
- "हर टॉपिक का अलग अलग एजेंट"
- "मैथ को अलग, फिजिक्स को अलग, हिंदी को अलग… टेस्ट का एजेंट… वो डिसाइड करेगा"
- "ये बार बार हर टॉपिक पे नहीं रिपीट होनी चाहिए… बच्चे से कंफर्मेशन ले करके… वो तरीका अपने अंदर रखो"

Then: **"सोचो ना, लगो नहीं… डीप रिसर्च करो… फिर प्लान बनाओ"**.

**Status:**
- **On hold until the research report arrives.** Nothing below is built.
- The UI review and fixes continue (`UI_ISSUES.md`).
- The open questions at the end are for the research to answer, not for me to guess.

## What the app already has (so nothing is built twice)

| Piece | Where | Can carry |
|---|---|---|
| Agent / planner on AnuLM | `Agent.kt` (rules, then the model's intent label, then multi-step) | Routing to a subject agent; today it routes phone tools |
| Lesson steps with mcq / short / blank, hints, "explain" text | `Learn.kt`, the class packs | The cards of a feed and the check questions |
| Per-skill mastery (new / learning / strong / again) | `Mastery.kt` | The "test agent" signal per topic |
| Learn style chosen by the child (full / short / step by step) | `LearnStyle`, Settings | The first, manual version of a learning profile |
| Child's facts and diary, plan, parent notes | `StudyMemory`, `ParentView` | Where a learning profile lives (on the phone) |
| Today's plan from yesterday's work | `TodayPlan`, `StudyPlan`, PlanCard | "A plan made for today from what went wrong" |
| Moving pictures per chapter | `AnimPlayer` / scenes in packs | The animated cards |
| अनु with moods (HELLO, THINK, CHEER) | `Anu(...)` | The tutor's face; THINK is the "सोच रहा हूँ" |
| पहले अंदाज़ा लगाओ (built 19 Dec) | `Learn.kt`, `LearnUi.kt` | One card type of the feed |

## 1. Swipe feed: "आज के 12 कार्ड" (effort M, about 3–4 days)

- A vertical pager (`VerticalPager`, Compose foundation; no new dependency).
- Each card is one of:
  - a fact from a pack step;
  - a moving picture (an existing scene, first 15 s);
  - a mini question (tap, or swipe left or right for true/false);
  - a "guess first" card.
- A **daily pack of 10–15 cards** from the child's class and plan, ending on "आज का पूरा ✓". No endless scroll.
- A parent can add one more pack.
- Every 4th card is a surprise question.
- A right answer opens a gift box with a **cosmetic, fixed, announced** reward: a hat for अनु, a piece of the village, or a sticker.
  - It is not random: the box shows what is inside before the first tap. This is the "no loot boxes" rule from the play plan.
- A wrong answer shows the right one kindly and the card **comes back** 2 and 5 days later. This is the existing "again" list in `Mastery`, scheduled.
- Light for low-end phones:
  - no video, only the existing scenes;
  - one card composed at a time.

## 2. The tutor you can see thinking (effort M, partly exists)

- अनु in THINK mood with a light "सोच रहा हूँ…" while AnuLM writes. Chat already shows something; this makes it the same everywhere.
- After a wrong answer the tutor writes **its own** short explanation in another way: a story, a village example, or a picture word.
  - This needs the model on the phone. Without it, the pack's `explain` text stays.
  - Badges say "इसी फ़ोन पर" only when the model really answered. This is honest: today `Ui.kt` already marks pack vs model answers.
- A "क्यों?" follow-up question after a right answer: one model call, cached per step.

## 3. Subject agents plus a test agent (effort L, about 1–2 weeks after research)

**Subject agents.** One teaching agent per subject: गणित, विज्ञान, हिंदी, English, सामाजिक विज्ञान. Each is a small config, not a new model:
- the teaching moves it prefers (maths: "draw it, then a worked step, then you try"; science: "do it at home first, then why"; Hindi: "read aloud, meaning, use in a sentence");
- the common mistakes for the class;
- which scene to show;
- the prompt prefix for AnuLM.

**Topic notes.** A topic gets only what differs from its subject: an analogy, a spoken practical such as "एक गिलास पानी लो…", and its check questions. No method is copied per topic, which is Pawan's "बार बार रिपीट नहीं".

**Test agent.** It gives a 3–5 question check, reads `Mastery` plus the learning profile (section 4), and decides:
- the pace;
- the next topic;
- which teaching move to try first.

**Routing.** A new branch in `Agent.kt`'s plan: study intent → test agent → subject agent → steps. This is rules first and the model second, the same pattern as today.

**Sample first.** One complete Class 6 topic (science: magnets, which has a scene and a home practical with a fridge magnet). Shown on the OPPO before any more topics.

## 4. Learning profile: "यह बच्चा कैसे सीखता है" (effort M)

**Where it lives.** On the phone only, as one FACT with the tag `type=profile` in `MemoryStore`. It is hidden from the child's memory list, as the plan is.

**Signals:**
- a quick "समझ आया? 👍 / 🤔" after each explanation;
- right or wrong on the next question, by explanation style;
- retries, time on a card, cards skipped.

**What it learns.** A score per teaching move (story / example / picture / steps / practical), plus pace and mistake types. The best move is reused on the next topic and keeps being updated (a simple bandit, no model training).

**For parents.** "आपका बच्चा कहानी से सबसे अच्छा सीखता है; अंश में अक्सर हर-अंश की गलती", plus how this changes week to week. This is in the For-parents section, which is also being researched.

**Pooled analytics across children** (which methods work for which topic): **designed for, not sent.** It needs Pawan's yes and a privacy note first. Listed under Needs Pawan.

## 5. More interactive lessons (with 3)

- A cartoon intro (अनु and the class mascot).
- A scene the child can touch or drag. The scene engine already takes taps; drag needs work in the engine.
- A spoken practical: अनु says the step and waits for "हो गया".
- A quick check, then the tutor's follow-up.
- Visuals are own-made or openly licensed, offline and light.

## Open questions for the research

1. Swipe feed vs short lessons for ages 6–12: what helps learning and does not become scrolling for its own sake? Card length, daily cap.
2. Which teaching moves per subject work in Indian primary classes (NIPUN Bharat, Pratham, TaRL)?
3. How to read "समझ आया?" honestly from young children (they press 👍 to move on).
4. What a mother wants to see in For-parents, read aloud, offline.
5. Rewards that keep a healthy daily habit without a compulsion loop.

## For the PC side

Listed in `docs/PC_MAC_SYNC.md`, to be generated with local qwen3 once the plan is agreed:
- per-subject teaching-move configs;
- per-topic analogies, practicals, common mistakes and check questions for Class 6 maths and science;
- feed cards (fact, true/false, guess) per chapter.
