# Play, suspense and rewards: plan (19 Dec 2026)

Pawan, 19 Dec (voice): rewards so children want to come back; interactive animations; game-like play; games hold
interest because of uncertainty, so study should have "what happens next".

## First principles

- The child: Class 1-12, village or small town, one shared and cheap phone (2-4 GB), often offline, Hindi first.
- A game is fun because the outcome is uncertain and the player's own action decides it. The uncertainty belongs
  in the **content** (what is the answer, what happens in the story, can I beat this question), never in the
  **reward** (no loot boxes, no random prizes, no "spin the wheel").
- Learning science agrees: guessing before learning (pretesting), retrieval, spacing and teaching someone else all
  raise recall; suspense that ends in an answer is itself the reward.
- A healthy habit, not a compulsion: no loss or guilt messages, a free rest day, no countdown pressure, no nagging
  notifications (one gentle reminder, already in Settings), no endless scroll, a daily time cap a parent can set.
- Light on the phone: drawn in Compose (no video, no new libraries), off in the lite look.

## Ideas, with effort (S = hours, M = 1-3 days, L = a week)

| # | Idea | What the child sees | Why it works | Effort | Order |
|---|---|---|---|---|---|
| 1 | **पहले अंदाज़ा लगाओ** (guess first) | Before a lesson: one of its questions, "अंदाज़ा लगाओ!". No marks for it. The answer stays hidden until the lesson's end, then अनु reveals it: "तुम्हारा अंदाज़ा सही था!" or "अब तुम्हें पता है!" | Pretesting effect; a question left open pulls the child through the lesson (suspense in the content) | S | **built first** |
| 2 | **बॉस सवाल** | At a chapter's end a friendly monster (drawn like अनु) with a health bar; the child does not know which question comes; each right answer knocks a heart off | Uncertainty of the question, own action decides | M | 2 |
| 3 | **मेरा गाँव** | Each finished chapter builds one part of the child's village (school, well, farm, pond, market, library), drawn in layers; it grows, never shrinks | Visible progress that belongs to the child; no loss | M | 3 |
| 4 | **कल का रहस्य सवाल** | One mystery question a day on the home; its answer opens tomorrow ("कल पता चलेगा!") | A reason to come back tomorrow without nagging | S | 4 |
| 5 | Stars, gentle streak with a rest day, badges per class | Stars for right answers and finished lessons (exists); the streak keeps one missed day a week; class badges in each class's look (ClassArt) | Habit without guilt | S-M | 5 |
| 6 | **पढ़ने की दौड़** | While reading aloud (reading meter), the class's character runs a track; right words move it | Turns a one-minute test into a race against your own last time | M | 6 |
| 7 | **रहस्य वाली कहानी** | A chapter as a mystery (who took the mangoes?); right answers unlock clues; the lesson ends on a cliffhanger the next one solves | Story suspense across lessons | L (needs writing per chapter) | 7 |
| 8 | **सिखाओ गुरुजी को** | A confused character asks the child to explain by voice; the model checks key points and the character "learns" | Learning by teaching | M (model prompt from the PC side) | 8 |
| 9 | **किताब से खेल** | Photo of a page → tap the right word, match pairs | Own book becomes a game | M | 9 |
| 10 | **घर के मिशन** | Count the leaves, measure a shadow, find 3 triangles; a photo as proof | Learning outside the screen | M (content) | 10 |
| 11 | **भाई-बहन मोड** | Pass-and-play quiz for 2-4 children on one phone | One shared phone is the reality | M | 11 |
| 12 | Weekly card for parents, daily time cap | In the parents' section: this week's minutes, lessons, words, reading speed; a cap (off, 30, 45, 60 min) after which अनु says "आज बहुत पढ़ लिया, कल मिलते हैं!" | Parents stay in charge | S-M | 12 |

Not done on purpose: random rewards, leaderboards against other children, streak-loss warnings, ads, pushes.

## Built: पहले अंदाज़ा लगाओ (19 Dec)

A fresh lesson opens with one question from its end: "पहले अंदाज़ा लगाओ!" No marks, a skip button.
When the child reaches that step, a chip says "यही था तुम्हारा अंदाज़े वाला सवाल! तुमने कहा था: …".
The summary shows what they guessed and the right answer, with अनु cheering if they were right.
A resumed lesson never asks again. Checked on the OPPO: `screens/guess/1_guess_card.jpg`, `2_step_chip.jpg`, `3_reveal.jpg`.
