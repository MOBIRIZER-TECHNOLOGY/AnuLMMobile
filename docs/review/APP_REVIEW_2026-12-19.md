# App review, 19 Dec 2026 (OPPO CPH2681, build 0ef7ee6)

Every screen opened on the real phone, a screenshot taken and looked at.
Screenshots: `docs/review/screens/` (480 px wide JPEGs, names below).

**Verdict:** the app works end to end and most screens look finished. It is not ready for children yet:
the study plan is not connected to "आज का पाठ", parents' notes leak into the child's memory screen
(and the child can delete them), and there are a handful of visible layout faults.

## Per screen

| Screen | File | What is showing | Problem |
|---|---|---|---|
| Splash | 01_splash | Plain indigo for about 1 s (the system splash: ColorOS shows no icon), then the app's own "अ" opening | Fine; the first second is blank on this phone |
| Onboarding: language | 02 | अनु, two big buttons | OK |
| Onboarding: board | 03 | CBSE / बिहार बोर्ड | OK |
| Onboarding: class | 04 | 1-12 grid | **"जल्द" badge cut in half at the bottom of every tile** |
| Onboarding: name, buddy | 05 | Name field, 12 buddies | OK; "नाम छोड़ो" sits at the very bottom edge |
| App tour | 06 | 📚 card, आगे | Uses an emoji, not अनु; fine |
| Home | 07, 08, 08b | Name, class, streak, copy check, today's lesson, subjects | "1 सितारे" should be "1 सितारा"; scrolled content goes under the status bar with no background |
| Class sheet | 09 | Same grid as onboarding | OK here (badges not cut) |
| Class 9 home | 10, 10b | "कक्षा 9 के अध्याय जल्द आ रहे हैं!" with ask and change class | OK |
| Subject (science, maths) | 11, 11b, 12 | Header ring, chips, chapter list | **Chapter numbers skip** (science 2,3,4,5,7…; maths 1,2,4…): the demo packs leave chapters out, a child will think something is missing |
| Chapter | 13, 13b, 13c | Hero, आगे सीखो, 4 tiles, stats, skills | Skill chip shows "· नया" with a stray dot; header scrolls under the status bar |
| Learn step | 14 | Step 2/4, read aloud, blank to fill | OK |
| Practice | 15 | Choices, 0/8 answered, check buttons | OK |
| Animated scene | 16, 16b | Magnets, captions, controls | OK |
| Progress | 17 | Streak, stars, 14-day calendar, subjects | OK |
| जाँचो tab | 18 | Copy check, page scan, 4 subject sheets | OK |
| मेरा tab | 19 | Progress, tasks, memory, settings | Parents' section only reachable from Settings |
| Tasks | 20 | Today's three lesson tasks, own tasks | OK |
| Memory ("मुझे क्या याद है") | 21, 33 | Things you told me, diary | **Plan shown as one long raw line starting "Study plan:" (English)**; **parent's note ("Gets nervous with…") shown as something the child said**; **"सब कुछ मिटाओ" deletes the plan and the parents' notes too** |
| Settings | 22, 22b, 22c | Name, buddy, language, theme, look, answer length, voice speed, reminder, board, class, more | **Selected "🪜 कदम-दर-कदम" chip shows only the icon** (text wraps out of the chip) |
| भाषा tab | 24 | Header, word of the day, words, reading speed, speaking | Back arrow on a tab root; content scrolls under the status bar |
| Words, quiz | 25, 26 | Topics with stars; चाचा quiz | OK |
| Reading speed | 27, 29, 29b | Story, level chips; result 55 and 151 a minute | "हिंदी कान तैयार हो रहा है…" for 6-10 s on first open |
| Maths level | 28 | "24 × 3 = ?" with 3 choices | OK |
| Chat | 30 | Anu, 5 suggestions, photo, voice, mic | OK |
| Plan talk | 31-31e | Hard subject → minutes → exam → 7-day plan | **Plan is a wall of text with codes ("सीखो विज्ञान 2 · शब्द: परिवार")**, today's line not highlighted; **home "आज का पाठ" ignores the plan** (32: still science ch 2/3 while the plan says science 2 + maths 1 + words) |
| Answer sheet | 34, 34b | Steps, camera/gallery/sample, 5 questions | "किताब तैयार हो रही है…" for ~10 s on first open |
| Class 10 maths (Hindi) | 35 | 14 chapters | OK |
| Home in English | 36 | Same as Hindi | "My progress" chip wraps to its own line |
| Parents' section | 40, 41 | Gate, map, sections | OK (tested in point 9) |

## Not working or half done

- Plan → today's lesson: not connected (`TodayPlan.today` never reads the saved plan; the plan only lives in memory).
- Parents' notes: stored as memory FACTs, so the child sees them and can wipe them.
- Copy check with a real photo of a child's handwriting: tested in earlier sessions, not re-run tonight.
- Reading meter with a real child on the mic: not tested (needs a person).
- 2 unit tests failed on main as well: `ChatDiaryTest.byDayAndByTopic`, `StudyMemoryTest.diaryByDay` (fixed the same night, see below).
- Fixed earlier tonight: books size showed "0 KB" (now 5.0 MB), Hindi recordings over 20 s came back empty.

## Top fixes, in order

1. Parents' notes and the plan out of the child's memory list and out of the child's "delete all".
2. Today's lesson follows the saved plan; plan shown as a short readable card with today highlighted.
3. Settings "कदम-दर-कदम" chip and onboarding "जल्द" badge layout.
4. Status-bar background when content scrolls (home, chapter, language).
5. Small text: "1 सितारा", stray "·", splash with अनु, chapter numbering note.

## Fixed the same night (checked on the OPPO)

| Fix | Code | Phone |
|---|---|---|
| 1. Plan and parents' notes out of the child's list, out of "सब कुछ मिटाओ" and "सब भूल जाओ"; never answered as "तुमने बताया था"; the parents' clear-all still wipes everything | `StudyMemory.childFacts`, `forgetAll(everything)` | Memory screen shows only the diary and questions |
| 2. "आज का पाठ" follows the plan (review of the last lesson, then the planned chapter); a new plan redoes today's card; plan text says "आज (शनि)", "कल (रवि)", "अध्याय N" | `StudyPlan.encode/tasksOn/KEY`, `TodayPlan.fromPlan/replan`, `KidViewModel.planCleared` | Plan with maths hard → home: review science 2, then new lesson maths 1 |
| 3. Settings chips take two lines and one row height ("🪜 कदम-कदम"); class tiles a fixed 108 dp | `SettingsScreen.Choice`, `Onboarding.ClassGrid` | Both show in full |
| 4. Status strip as soon as a list with a coloured banner moves (chapter, subject), added to भाषा; solid, not 92 % | `StatusScrim(ls)` | Chapter and भाषा scrolled: clock on cream |
| 5. "1 सितारा", "✨ नया" instead of "· नया" | KidHome, ChapterScreen, ParentsScreen | Seen |

Not changed: chapter numbering gaps (content of the demo packs), today card header follows the next step's subject (by design).
Tests: 401 run, 0 failed, 2 skipped. The 2 old failures were the PC's Java not treating Devanagari as letters in `कल\b` (Android's ICU does), fixed with a lookahead; checked by the tests only (adb cannot type Hindi into the chat).
