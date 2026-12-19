# UI issues: list and status (19 Dec 2026)

**232 issues found, 230 fixed so far.** 19 are high (broken, unreadable or unusable); 0 high still open. The rest are worked through screen by screen, high and medium first.

After screenshots: batch 23 `screens/batch23/` (Settings in groups, parents' map key); batch 22 `screens/batch22/` (Learn and practice top bar, Speak tab); batch 21 `screens/batch21/` (words quiz with अनु, shared answer option); batch 19 `screens/batch19/` (magnets scene, English and Hindi); batch 18 `screens/batch18/` (Me tab, tour); batch 17 `screens/batch17/` (level check replay in the top bar); batch 16 `screens/batch16/` (class sheet, to-do undo; also fixes a B158 regression: in the class sheet every tile grew to the full sheet height); batch 15 `screens/batch15/` (word of the day, progress month, test papers); batch 6 `screens/batch6/` (class symbols grow with age, class tiles at font 1.4×, home tile names); batch 4 `screens/batch4/` (subject gradients, English cards, test paper tile, to-do opens the lesson); batch 3 `screens/batch3/` (progress ring, Me tab, to-do, level check marks, learn line height); batch 2 `screens/batch2/` (onboarding colours, settings info card, words quiz tints, home). Batch 1 and the class tiles: `screens/` and `before_after.png`.

Found on the OPPO (screenshots in `screens/`, light and dark) and in a read of every Compose screen.
Severity: high = broken, unreadable or unusable; med = clearly below a world-class app; low = polish.

## A. Seen on the phone

| # | Screen | Issue | Sev | Fixed |
|---|---|---|---|---|
| A1 | Splash | Blank indigo screen for ~1 s, then an "अ" tile with the name: not a logo | high | yes: अनु icon on the system splash, अनु + AnuLM wordmark |
| A2 | Launcher icon | Speaking-अ icon does not match the mascot | med | yes: अनु icon (option d) |
| A3 | Class tiles (onboarding, settings, sheet) | Five repeating colours, all alike, "कक्षा" only: boring | high | yes: ClassArt, own colour, picture and word per class |
| A4 | Class tiles | "जल्द" badge cut in half at the bottom | high | yes |
| A5 | Settings | Chosen "कदम-दर-कदम" chip shows only its icon | high | yes |
| A6 | Settings | Unselected chips drew a double border after a padding change | med | yes |
| A7 | Home / chapter / subject / भाषा | Scrolled content runs under the clock | med | yes: StatusScrim(ls) |
| A8 | Home | "1 सितारे" | low | yes |
| A9 | Home | Third chip "मेरी प्रगति" duplicates the two others; wraps in English | med | yes: removed |
| A10 | Chapter / parents | Skill chip "· नया" with a stray dot | low | yes: ✨ नया |
| A11 | Memory (child) | Study plan shown as one long English-prefixed line | high | yes: plan not in the child's list |
| A12 | Memory (child) | Parents' notes shown as things the child said; child could delete them | high | yes |
| A13 | Plan | 7-day plan a wall of text with codes ("सीखो विज्ञान 2") | high | yes: PlanCard |
| A14 | Plan / home | "आज का पाठ" ignored the plan | high | yes: TodayPlan.fromPlan |
| A15 | Chat | Loading screen and mark still the old "अ" tile | med | yes: अनु |
| A16 | भाषा tab | Back arrow on a tab's own page | med | yes |
| A17 | भाषा tab | "अब तक 0 वाक्य सही बोले" on day one | low | yes: invitation |
| A18 | Subject | "प्रगति" chip alone on a second row | low | yes: short labels |
| A19 | Subject / check / sheet | Board-style sheet has three names (उत्तर पुस्तिका, उत्तर-पत्र जाँच, जँचवाओ) | med | yes: टेस्ट पेपर |
| A20 | Learn | Header "कक्षा 6 विज्ञान · …" took two lines | low | yes: chapter only |
| A21 | Subject | Chapter numbers skip (science 1, 6; maths 3) in the demo packs | med | no: content (PC packs) |
| A22 | Reading meter | "हिंदी कान तैयार हो रहा है…" for 6-10 s, no progress | med | yes: SlowWait: spinner, "the first time takes about 10 seconds", seconds so far (not seen on the emulator: its ear was already loaded) (batch 20) |
| A23 | Answer sheet | "किताब तैयार हो रही है…" ~10 s on first open | med | yes: the same SlowWait (batch 20) |
| A24 | Scene | Animation area mostly empty; small magnets at the top | low | yes: panel as tall as picture + line + buttons (no gap); magnets 4.2 × 1.2 instead of 3.6 × 0.9; the lower half is where the second pair appears (batch 19) |
| A25 | Scene | Controls explained by a small grey tip | low | yes: tip removed; the engine's buttons carry words (batch 19) |
| A26 | Progress | Calendar has no month name | low | yes: month name after "Last 14 days", both months when the days cross one (batch 15) |
| A27 | Me tab | Large empty area; parents' section only via Settings | low | yes: "For grown-ups" row on the Me tab (its own maths question still guards it) (batch 18) |
| A28 | Memory (child) | Big red "सब कुछ मिटाओ" always on screen for a child | med | yes: a quiet outlined button, still asks first (batch 8) |
| A29 | Settings | One long page, no grouping | med | yes: four cards (me; language and look; Anu's voice and answers; study reminder) and "More", each with a heading (batch 23) |
| A30 | Words quiz / level check | Thin bar, empty lower half, no अनु | low | yes: level check: thicker bar (B128) and अनु docked while reading; words quiz: an अनु card under the choices (batch 21) |
| A31 | Onboarding | "नाम छोड़ो" at the very bottom edge | low | yes: removed; it did what "Let's start!" does and the field says the name can be skipped (batch 18) |
| A32 | Tour | Emoji pictures instead of अनु / tab icons | low | yes: the tab icons, and page 3 now says "Speak/बोलो" like its tab (was "Language/भाषा") (batch 18) |
| A33 | Home | Today card header follows the next step's subject (science while the plan is maths) | low | no (by design) |
| A34 | Practice (dark) | Disabled "मेरे उत्तर जाँचो" barely visible | med | yes: readable disabled colours on dark (batch 8) |
| A35 | Learn | No "guess first" moment: nothing open to find out | med | yes: पहले अंदाज़ा लगाओ |
| A36 | Learn | "पहले अंदाज़ा लगाओ" asked again on a chapter already studied | med | yes: only on a chapter never opened |

## B. From reading every screen's code (contrast, TalkBack, touch size, wording)

Contrast ratios are computed from the hex values in the code. B-numbers follow the audit's order.

| # | File:line | Issue | Sev | Suggested fix | Fixed |
|---|---|---|---|---|---|
| B1 | KidUi.kt:125 | A tappable StatChip has a minimum height of only 40 dp | med | Use `heightIn(min = 48.dp)` when `onClick != null` | yes: 48 dp when tappable |
| B2 | KidUi.kt:131 | StatChip label has `maxLines=1` and no ellipsis | low | Add `TextOverflow.Ellipsis` or allow 2 lines | yes: ellipsis was already there (checked in batch 7) |
| B3 | KidUi.kt:129 | The chip's emoji is merged into what TalkBack reads ("fire 3 days") | low | Hide the emoji from semantics; set a clear label | yes: emoji hidden from TalkBack |
| B4 | KidUi.kt:178 | The emoji in KidTopBar is read before the heading ("check mark My tasks") | low | Hide the emoji from TalkBack | yes: emoji hidden from TalkBack |
| B5 | KidUi.kt:275 | `onSoft()` darkens by only 25%; cyan, orange and FF6D00 text gives about 4:1 (fails AA) | med | Darken more, or pick the shade by contrast | yes: onSoft darker (0.4) |
| B6 | KidUi.kt:137,153 | ProgressRing and FillBar have no progress semantics, so TalkBack cannot read progress | med | Add `semantics { progressBarRangeInfo }` | yes: progressBarRangeInfo on ring and bar |
| B7 | KidUi.kt:117 | Avatar emoji size in sp inside a fixed dp circle overflows at large font scale | low | Size it in dp, not scaled sp | yes: emoji sized from the circle in dp (batch 13) |
| B8 | KidUi.kt:257 | BigButton's emoji is read aloud ("rocket, Let's start") | low | Hide the emoji from semantics | yes: emoji hidden from TalkBack |
| B9 | Theme.kt:140 | English Caption is 12 sp and is used for instructions (rows 64, 74, 109, 197) | low | Use 14 sp or more for instructions to children | yes: Caption 13 sp in English too (batch 12) |
| B10 | Theme.kt:58-66 | The English type scale leaves labelSmall at 11 sp (used in rows 99, 174) | low | Set labelSmall/labelMedium to at least 12–13 sp | yes: labelSmall 12 sp, labelMedium 13 sp (batch 12) |
| B11 | Catalog.kt:22 | `KidSubject.title()` has no fallback when one language's title is blank, so a header can be empty | low | `.ifBlank { other }`, as KidChapter does | yes: falls back to the other language (batch 7) |
| B12 | KidShell.kt:203 | NeedsPack top-bar title is `""` when the subject is unknown | low | Fall back to "Study"/"पढ़ाई" | yes: "पढ़ाई" when the subject is unknown |
| B13 | KidShell.kt:213-214 | A failed load shows the same "needs its model, open chat" text as a missing model | med | Separate failed message with a retry | yes: failed vs missing told apart |
| B14 | KidShell.kt:214 | "मॉडल" is jargon on a child's screen | low | "पढ़ाई का साथी अभी तैयार नहीं" | yes: "पढ़ाई का साथी", no "मॉडल" |
| B15 | KidHome.kt:84 | ReplayButton is squeezed into a 36 dp Box (target under 48 dp) | med | Use a 48 dp box, or put it in the row's end slot | yes: 48 dp |
| B16 | KidHome.kt:77,103 | The avatar (labelled "My profile") and the gear icon both open Settings | low | One entry, or label the avatar "Settings" | yes: avatar labelled "My profile and settings" (batch 15) |
| B17 | KidHome.kt:103 | "सेटिंग" here, but "सेटिंग्स" in KidUi:217 and Ui S.agentSettings | low | Use one spelling everywhere | yes: सेटिंग्स everywhere |
| B18 | KidHome.kt:98 | Class pill text has `maxLines=1` and no overflow | low | Add ellipsis | yes: ellipsis (batch 7) |
| B19 | KidHome.kt:110 | Streak chip text `onSoft(FF6D00)` is about 4:1 | med | Use a darker text tone | yes: via onSoft |
| B20 | KidHome.kt:110-113 | All three stat chips open the same Progress screen | low | Merge them, or deep-link each one | yes: two chips since A9; both numbers head the Progress screen they open (batch 18, checked) |
| B21 | KidHome.kt:129 | Voice tile is "Voice"/"बोलकर पढ़ो", but the chat calls the same tool "Talk to me"/"बोलकर पूछो" (Ui:613) | med | One name for the live tutor | yes: home tile is "बोलकर पूछो" / "Talk to me", as in the chat (batch 6) |
| B22 | KidHome.kt:85,122 | "कॉपी जँचवाओ" and "कॉपी जाँचो" here; "कॉपी जाँचें" in Ui S.checkCopy | low | Use one verb form | yes: "कॉपी जाँचो" everywhere (batch 12) |
| B23 | KidHome.kt:145-148 | White bodySmall on the 00897B→26A69A gradient (4.3 to 3.0:1) | med | Darker teal, or a scrim | yes: #00796B→#00897B |
| B24 | KidHome.kt:179 | While subjects load: an empty 120 dp box with no progress | med | Skeleton cards or a spinner | yes: a spinner while subjects load (batch 6) |
| B25 | KidHome.kt:209 | Tool tile titles `onSoft()` on cyan and orange are about 4:1 | med | Darker text tone | yes: via onSoft |
| B26 | KidHome.kt:210 | Tool tile title has `maxLines=2` and no overflow | low | Add ellipsis | yes: ellipsis (batch 7) |
| B27 | KidHome.kt:233-235 | White text on the subject gradient; science and English ends are about 2.2:1 | med | Darken color2, or add a scrim behind the text | yes: light ends ≥3:1 (science, English, social) |
| B28 | KidHome.kt:234 | Shows "1 chapters" (no singular) | low | Singular form for 1 | yes: 1 chapter |
| B29 | KidHome.kt:273 | Done steps at alpha 0.75 white on the gradient lose more contrast | low | Use a tick instead of fading | yes: no fading; the tick shows done (batch 13) |
| B30 | KidHome.kt:291 | Subject-colour text on the white button; English E65100 is 3.8:1 | low | Darker shade for text | yes: darker shade of the subject colour on the white button (batch 13) |
| B31 | SubjectScreen.kt:51 | `if (!kid.loaded) return`: a blank screen with no bar and no spinner | low | Show the top bar and a spinner | yes: LoadingScreen spinner (batch 7) |
| B32 | SubjectScreen.kt:68 | "Check my answer sheet" here, "Check my answers" in ChapterScreen:124, "Check an answer sheet" in TabScreens:59, all for the same action | med | One label | yes: "टेस्ट पेपर" everywhere |
| B33 | SubjectScreen.kt:104 | White bodyMedium at alpha 0.92 sits over the light end of the gradient | low | Scrim, or a darker color2 | yes: full white (also on Home and Chapter banners) (batch 13) |
| B34 | SubjectScreen.kt:110 | "100%" at 18 sp in a fixed 76 dp ring overflows at large font scale | low | Size in dp, or shrink to fit | yes: % sized in dp (batch 13) |
| B35 | SubjectScreen.kt:122 | ChapterRow's TalkBack label leaves out the stars and "moving pictures" | low | Add them to the label | yes: label adds stars and moving pictures (batch 13) |
| B36 | SubjectScreen.kt:135 | "Moving pictures" here, "See it move" in ChapterScreen:142 and LearnUi:224, for the same feature | low | Use one name | yes: "Moving pictures" / चलती तस्वीर |
| B37 | ChapterScreen.kt:56 | Blank screen while `!kid.loaded` | low | Show bar and spinner | yes: LoadingScreen spinner (batch 7) |
| B38 | ChapterScreen.kt:72 | The decorative 140 sp chapter number is read by TalkBack | low | `invisibleToUser()` | yes: clearAndSetSemantics (batch 7) |
| B39 | ChapterScreen.kt:95-96 | Topic chips: white labelMedium on a white-22% chip over the gradient (lighter than the banner) | med | Darker chip fill | yes: darker chip under white text (batch 8) |
| B40 | ChapterScreen.kt:124 | "Check my answers" opens the paper check; LearnUi:73 uses the same words for marking in-app answers | med | "Check my paper answers" vs "Mark my answers" | yes: chapter tile is "टेस्ट पेपर" |
| B41 | ChapterScreen.kt:129 | Action tile's TalkBack label is the title only; the subtitle is not read | low | Label = title + sub | yes: label = title + sub (batch 12) |
| B42 | ChapterScreen.kt:133 | Practice tile title `onSoft(FF7043)` is about 4:1 | med | Darker tone | yes: via onSoft |
| B43 | ChapterScreen.kt:142 | Emoji inside the section heading is read aloud | low | Keep the emoji out of the heading text | yes: no emoji in the heading (batch 12) |
| B44 | ChapterScreen.kt:167 | "Best practice: 72%" is ambiguous; ProgressScreen:173 says "Best practice score" | low | Use "Best practice score" everywhere | yes: "Best practice score" |
| B45 | ChapterScreen.kt:187 | "Look at these again" here, "Try again:" in ProgressScreen:178, "Again" in SkillList, for the same idea | low | One phrase | yes: "Look at these again" / "इन्हें फिर से देखो" (batch 12) |
| B46 | ChapterScreen.kt:189,210 | `maxLines=2` with no ellipsis | low | Add ellipsis | yes: ellipsis (batch 7) |
| B47 | ChapterScreen.kt:213 | "सीख रहे" here, "सीख रहा" in ParentsScreen:313 | low | Use one form | yes: सीख रहा |
| B48 | ChapterScreen.kt:207 | "कौशल" is a hard word for young children | low | "क्या-क्या आता है" | yes: "इस अध्याय में क्या-क्या आता है" (batch 12) |
| B49 | LearnUi.kt:60 | Step is "चरण" here but "कदम" in ChapterScreen:114 and in LS.learnSub | low | Use one word | yes: कदम |
| B50 | LearnUi.kt:65 | "सुन रहा है… बोलकर रुको" is unclear | low | "सुन रहा हूँ… बोलकर रुक जाओ" | yes: सुन रहा हूँ… बोलकर रुक जाओ |
| B51 | LearnUi.kt:74 | "%d / %d के उत्तर दिए" is awkward Hindi | low | "%2$d में से %1$d के उत्तर दिए" | yes: "8 में से 3 के उत्तर दिए" |
| B52 | LearnUi.kt:172 | Back arrow says "Close"/"बंद करो", but "Back"/"पीछे" everywhere else | low | Use "पीछे" | yes: पीछे |
| B53 | LearnUi.kt:170-182 | The Learn/Practice header is not KidTopBar: no "फिर सुनाओ", a different layout | med | Reuse KidTopBar with `say` | yes: KidTopBar (back, title, "read again", home) with the stars as a chip; practice shows the chapter alone; the guess-first options use AnswerOption too (batch 22) |
| B54 | LearnUi.kt:175-179 | The stars pill reads only "3" (the icon has no label) | med | Label "3 stars"/"3 सितारे" | yes: "3 सितारे" label |
| B55 | LearnUi.kt:212 | 19 sp text with lineHeight 28 sp replaces the Hindi 1.65× line height (31 sp), so matras get clipped | med | Use `.fit()` after `.copy()` | yes: fit() after copy |
| B56 | LearnUi.kt:231 | Question text 21 sp with lineHeight 30 sp, below the roughly 35 sp Devanagari needs | med | Use `.fit()` after `.copy()` | yes: fit() after copy |
| B57 | LearnUi.kt:237-239 | MCQ option is clickable with no role or selected state | med | `selectable(role = RadioButton)`, as Practice:463 does | yes: selectable, RadioButton role |
| B58 | LearnUi.kt:242 | `"ABCD"[k]` crashes when a step has more than 4 options (Practice:459 guards this) | high | `getOrElse(k) { "${k+1}" }` | yes: number after the 4th letter |
| B59 | LearnUi.kt:246-247 | Right/wrong icons have a null contentDescription, so the result is not announced | med | Add "right"/"wrong" stateDescription | yes: right / not right state |
| B60 | LearnUi.kt:264 | "Right" feedback text: green #1E9E6A on a 14% green tint, about 2.8:1 | high | Use onSurface text, green only for the icon | yes: text in onSurface |
| B61 | LearnUi.kt:274 | Instruction "Tap an answer…" is in 12 sp Caption | low | Use bodyMedium | yes: bodyMedium (batch 10) |
| B62 | LearnUi.kt:276 | Shows only "…" while it writes down speech, with no progress | low | Small spinner and "लिख रहा हूँ…" | yes: spinner and "लिख रहा हूँ…", announced (batch 16) |
| B63 | LearnUi.kt:286 | Stop-listening FilledIconButton: icon contentDescription is null | high | "Stop"/"रोको" | yes: सुनना रोको |
| B64 | LearnUi.kt:289 | Send FilledIconButton: icon contentDescription is null | high | "Send"/"भेजो" | yes: भेजो |
| B65 | LearnUi.kt:287 | Mic is disabled silently when there is no multimodal engine | low | Hide it, or explain why | yes: no mic without a speech engine; Send instead, hint says "type it" (batch 16) |
| B66 | LearnUi.kt:292 | Next button has a fixed `height(56.dp)`; text clips at large font | low | `heightIn(min = 56.dp)` | yes: heightIn(min 56 dp) (batch 7) |
| B67 | LearnUi.kt:322 | Right answer in green on white, about 3.4:1 | med | Darker green, e.g. #0E7A50 | yes: GoodText #0E7A50 |
| B68 | LearnUi.kt:327-328 | Summary buttons have fixed heights | low | Use `heightIn` | yes: heightIn on the summary and sheet buttons (batch 7) |
| B69 | LearnUi.kt:397 | "3 of 8 answered" is in 12 sp Caption | low | Use bodyMedium | yes: bodyMedium (batch 8) |
| B70 | LearnUi.kt:427 | The 3 result stars have null descriptions, so the rating is not announced | med | Row label "2 of 3 stars" | yes: "3 में से 2 सितारे" |
| B71 | LearnUi.kt:445-446 | Partly right marks in amber #FFB627 on white, about 1.8:1 | high | Darker amber text (#8A5A00) | yes: dark amber #9A6400 |
| B72 | LearnUi.kt:447 | Result icon contentDescription is null | med | "Right"/"needs fixing" | yes: सही / सुधारना है |
| B73 | LearnUi.kt:454-463 | Radio options are not inside a `selectableGroup()` | low | Wrap them in `selectableGroup` | yes: both option lists in a selectableGroup (batch 16) |
| B74 | LearnUi.kt:467 | White letter on the green circle, about 3.4:1 | low | Darker green | yes: darker green 2E7D32 (batch 10) |
| B75 | LearnUi.kt:474 | Answer field has a placeholder only, no label | low | Add a label or a contentDescription | yes: answer field labelled for TalkBack (batch 11) |
| B76 | LearnUi.kt:511-514 | Photo and Gallery buttons: fixed height, `maxLines=1`, no ellipsis, half width each | med | `heightIn`, allow 2 lines | yes: heightIn, two lines, centred (batch 6) |
| B77 | LearnUi.kt:518 | Every voiceNote shows in red errorContainer (NoteBar elsewhere uses a calm caution colour) | low | Use NoteBar | yes: NoteBar (calm caution colour) (batch 14) |
| B78 | LearnUi.kt:544 | Scanned sheet image has a null contentDescription | low | "Your answer sheet" | yes: "तुम्हारी उत्तर-पुस्तिका" (batch 7) |
| B79 | LearnUi.kt:561 | A partly right answer shows "✗" (in amber) | med | Use "½" or "~" for partial | yes: ½ for part marks |
| B80 | LearnUi.kt:564 | Score in amber or green on white is low contrast | med | Darker tones | yes: green is 0E7A50, 5.4:1 on white (batch 3/6) |
| B81 | LearnUi.kt:624 | Hindi shows "1 सितारे": the singular branch is English-only | med | Add "1 सितारा" | yes: 1 सितारा |
| B82 | LearnUi.kt:640 | ChapterPicker subject row: no role or expanded state, null icon, about 40 dp tall | med | Add role and stateDescription, `heightIn(48)` | yes: 48 dp, Role.Button, open/closed state (batch 6) |
| B83 | TabScreens.kt:29 | The tab is "Learn", but the tour (Welcome:124) calls the same tab "Study" | med | Same word in both places | yes: Learn in the tour too |
| B84 | TabScreens.kt:31 | Spoken-English tab is "Language"/"भाषा", easy to confuse with Settings › Language | low | "Speak English"/"बोलो" | yes: "बोलो"/"Speak" (batch 10) |
| B85 | TabScreens.kt:46 vs KidHome:76, EnglishScreen:53 | The four tab-root headers differ (custom header, KidTopBar, gradient banner) | med | One header pattern for tab roots | yes: Check, Speak and Me share KidTopBar (tab icon and name, "read again", no back); the Speak banner is a card under it. Home keeps its greeting row (avatar, class switcher) on purpose (batch 22) |
| B86 | TabScreens.kt:58 | With no subjects, the answer-sheet section vanishes with no message | low | Add an empty-state line | yes: empty-state line (batch 14) |
| B87 | TabScreens.kt:61 | Every subject row has the same subtitle and the same generic Assignment icon | low | Use SubjectIcon and the chapter count | yes: chapter count in the subtitle (batch 14) |
| B88 | TabScreens.kt:96 | "What I remember" next to "My progress/My tasks" reads as the child's memory | med | "What Anu remembers"/"अनु को क्या याद है" | yes: अनु को क्या याद है |
| B89 | TabScreens.kt:109 | HeroButton's TalkBack label is the title only | low | Label = title + sub | yes: label = title + sub (batch 12) |
| B90 | TabScreens.kt:97 | HubRow `onSoft(EF6C00)` and `onSoft(00A884)` are about 4.4:1 | low | Darker tone | yes: via onSoft |
| B91 | ProgressScreen.kt:64 | "1 stars"/"1 सितारे" | low | Singular forms | yes: 1 सितारा |
| B92 | ProgressScreen.kt:70 | While loading, `subjects` is empty, so it wrongly shows "chapters coming soon" | med | Check `kid.loaded` first | yes: waits for loaded |
| B93 | ProgressScreen.kt:128 | Hindi weekday letters "श" and "शु" look almost the same | low | "शनि"/"शुक्र", or 2-letter forms | yes: full short day names (batch 10) |
| B94 | ProgressScreen.kt:135 | Weekday letters use labelSmall (11 sp in English) | low | 12–13 sp | yes: labelMedium (batch 10) |
| B95 | ProgressScreen.kt:138 | "Today has a ring" (doc comment) but `padding(2.dp)` after background draws nothing | med | Add `border(2.dp, …)` for today | yes: ring on today |
| B96 | ProgressScreen.kt:139 | Day numbers are 12 sp | low | 13–14 sp | yes: 13 sp |
| B97 | ProgressScreen.kt:159 | Chapter progress card has no label, so TalkBack reads 5+ lines | low | Give it a short label | yes: short TalkBack label (batch 14) |
| B98 | EnglishScreen.kt:56 | Back arrow on a tab-root screen | med | Remove it, as Check and Me do | dup of A16 |
| B99 | EnglishScreen.kt:54,63-64 | White text on the 1565C0→26A69A gradient (end about 3:1) | med | Darker end colour | yes: end #00897B |
| B100 | EnglishScreen.kt:69 | "0 sentences said right so far", and "1 sentences" | low | Hide at 0; singular for 1 | dup of A17 |
| B101 | EnglishScreen.kt:93 | Conversation card's TalkBack label is always Hindi (`titleHi`), even in English | med | `tr(lang, sc.title, sc.titleHi)` | yes: label in the UI language |
| B102 | EnglishScreen.kt:97 | Hindi title is the main line on the English UI, without `.fit()` (matras clipped) | med | Order by language, and use `.fit()` | yes: UI language on top, fit() |
| B103 | EnglishScreen.kt:106-108 | A 3-sentence "How it works" paragraph in 12 sp Caption | med | bodyMedium, or a short bullet list | yes: bodyMedium |
| B104 | EnglishScreen.kt:147-149 | Hindi meaning and example shown on the English UI without `.fit()` | low | Use `.fit()` | yes: .fit() on the Hindi lines (batch 11) |
| B105 | EnglishScreen.kt:151 | The 🔊 emoji is the only sign the card speaks; the label lacks "tap to hear" | low | Speaker Icon plus label | yes: speaker icon in a circle; label says "Tap to hear it" (batch 15) |
| B106 | EnglishScreen.kt:156 | Word topics are called "विषय", the same word as school subjects on Home | low | "टॉपिक"/"समूह" | yes: "टॉपिक" (batch 12) |
| B107 | EnglishScreen.kt:91 | No talk scenes leaves a "Conversations" heading over nothing | low | Hide the heading when empty | yes: heading hidden when there are no scenes (batch 11) |
| B108 | WordsScreen.kt:64 | "1 stars"/"1 सितारे" in the label | low | Singular forms | yes: 1 सितारा |
| B109 | WordsScreen.kt:69 | Hindi alternate title in bodySmall without `.fit()` on the English UI | low | `.fit()` | yes: .fit() (batch 13) |
| B110 | WordsScreen.kt:72 | Amber ★☆ on soft purple, about 2:1; empty stars barely visible | med | Darker star colour, or an outline icon | yes: dark amber stars |
| B111 | WordsScreen.kt:105 | Material LinearProgressIndicator (the end dot LearnUi:137 calls a bug); no "3 of 10" | low | Use FillBar and add a count | yes: FillBar and "Word 3 of 10" (batch 12) |
| B112 | WordsScreen.kt:120 | Correct option bg hard-coded #E8F5E9, text uses the theme colour, unreadable in dark mode | high | `soft(green)` + `onSurface` | yes: soft() tint |
| B113 | WordsScreen.kt:133 | Feedback box hard-coded #E8F5E9/#FFF3E0 with theme text, unreadable in dark mode | high | Themed containers | yes: soft() tints |
| B114 | WordsScreen.kt:124-125 | Right/wrong is a ✓/✗ glyph only; the TalkBack label (`c`) leaves out the result | med | Add stateDescription | yes: label says सही / सही नहीं |
| B115 | ReadingScreen.kt:84,128 | "■" glyph used as the button emoji and in the instruction (TalkBack: "black square") | low | Stop Icon plus words | yes: ⏹️ and the button named in the tip (batch 12) |
| B116 | ReadingScreen.kt:99 | Level chips: `maxLines=1`, no overflow, 4 in a row ("कक्षा 4+") | low | Ellipsis, or FlowRow | yes: ellipsis (batch 13) |
| B117 | ReadingScreen.kt:96-100 | The selected level is shown by colour only; no selected semantics | med | `semantics { selected = on }` | yes: selected semantics |
| B118 | ReadingScreen.kt:107,130 | With no passage there is no story, but "Start reading" still shows and does nothing | med | Empty-state message, hide the button | yes: "इस स्तर की कहानी अभी नहीं है", no button |
| B119 | ReadingScreen.kt:121 | Timer can show "0:60 / 1:00" | low | Format as m:ss | yes: m:ss |
| B120 | ReadingScreen.kt:130 | White on #00897B, 4.3:1 | low | Darker teal | yes: #00796B |
| B121 | ReadingScreen.kt:131 | "Getting the Hindi ear ready…" shows no progress | med | Add a spinner | yes: spinner |
| B122 | ReadingScreen.kt:145 | "words right a minute" is awkward English | low | "correct words per minute" | yes: correct words per minute |
| B123 | ReadingScreen.kt:187-190 | Fixed 120 dp chart: bars have no dates, only a number | low | Add day labels | yes: a date under each bar; TalkBack reads date and speed (batch 17) |
| B124 | LevelCheckScreen.kt:78 | Correct option bg hard-coded #E8F5E9 with theme text, unreadable in dark mode | high | Themed soft colour | yes: soft() tint |
| B125 | LevelCheckScreen.kt:76-81 | Right/wrong is a border colour only; no icon, nothing for TalkBack | med | ✓/✗ icon plus stateDescription | yes: ✓/✗ mark and label |
| B126 | LevelCheckScreen.kt:61 | Moves on 700 ms after a wrong answer, too fast to take in | low | About 1.5 s, or a Next button | yes: 1.5 s after a wrong answer (batch 9) |
| B127 | LevelCheckScreen.kt:72 | Replay button sits inside the card, not in the top bar as on other screens | low | KidTopBar `say` | yes: KidTopBar `say`, card button removed (batch 17) |
| B128 | LevelCheckScreen.kt:63 | Material progress bar (end dot) instead of FillBar | low | FillBar | yes: FillBar (batch 12) |
| B129 | ParentsScreen.kt:208-216 | The downloads card is empty while sizes are computed | med | Spinner or placeholder rows | yes: spinner while sizes load (batch 9) |
| B130 | ParentsScreen.kt:260 | Map node counts are emoji only: "✅3 🌱2 🔁1" | med | Words: "3 पक्का · 2 सीख रहा" | yes: a key under the map says what ✅ 🌱 🔁 mean, and TalkBack uses the same words; the stars node is "सितारे", not a second "शब्द" (batch 23) |
| B131 | ParentsScreen.kt:275 | Fixed 300 dp map with up to 9 nodes, which overlap | med | Fewer nodes, or a list | yes: at most six nodes round the child, the rest as chips below (not seen with nine on screen: the test profile has five) (batch 20) |
| B132 | ParentsScreen.kt:301-302 | Node labels `maxLines=1` with no ellipsis in 116 dp | med | Add ellipsis | yes: ellipsis |
| B133 | ParentsScreen.kt:265 | Node says "Notes"/"बातें", the section says "Your notes"/"आपके नोट" | low | Same word | yes: "आपके नोट" on both (batch 9) |
| B134 | ParentsScreen.kt:321 | "1 answers" | low | Singular | yes: 1 answer |
| B135 | ParentsScreen.kt:325,344 & MemoryScreen:137 | Delete is "भूलो", "हटाओ" and "मिटाओ" | low | One verb | yes: "मिटाओ"/"Delete" everywhere (batch 11) |
| B136 | ParentsScreen.kt:356 | InfoCard actions "See"/"Check"/"Change" have no context for TalkBack | low | Add the topic to the label | yes: TalkBack reads the action with its topic (batch 15) |
| B137 | ParentsScreen.kt:369 | Edit dialog title is just "Change" | low | "Change note" | yes: "नोट बदलो" (batch 9) |
| B138 | ParentsScreen.kt:202 | `"⭐".repeat(s)` is read as "star star star" | low | "3 stars" text | yes: "⭐ 3 सितारे" text (batch 9) |
| B139 | SettingsScreen.kt:151 | "Everything stays on this phone" is a BigButton with `onClick = {}`: looks tappable, does nothing | med | Make it a plain info card | yes: plain info card |
| B140 | SettingsScreen.kt:65 (also ProgressScreen:58, MemoryScreen:68, ParentsScreen:78, ReadingScreen:73, WordsScreen:99) | KidTopBar has no `say`, so no "फिर सुनाओ", though KidUi:201 says every kid screen has it | med | Pass `say` on each | yes: Settings, Progress, Memory, Parents, Reading (batch 6), the word quiz reads the question and the word (batch 23) |
| B141 | SettingsScreen.kt:102 | "Normal" has no emoji; its siblings do | low | Add one | yes: 🚶 |
| B142 | SettingsScreen.kt:99 | "कदम-कदम" here, "कदम-दर-कदम" in ParentsScreen:144 | low | One term | yes: कदम-कदम |
| B143 | SettingsScreen.kt:89 | "phones under 3 GB" is jargon for a child | low | "धीमे फ़ोन पर अपने-आप" | yes: "धीमे फ़ोन पर" |
| B144 | MemoryScreen.kt:117 | "1 things"/"1 बातें", "1 diary lines"/"1 लाइनें" | low | Singular forms | yes: singular forms (batch 9) |
| B145 | MemoryScreen.kt:76 | The Undo banner is inside the list and scrolls away | low | Use a Snackbar | yes: undo bar above the list, never scrolls away, announced (batch 17) |
| B146 | MemoryScreen.kt:58 | A read error quietly shows "Nothing yet" | low | Show an error note | yes: "could not open my memory" note instead of "Nothing yet" (batch 17) |
| B147 | TodoScreen.kt:144 | Delete IconButton: icon contentDescription is null | high | "Delete: task" | yes: हटाओ: <task> |
| B148 | TodoScreen.kt:132 | Task row toggles with no checkbox role or checked state | med | `toggleable(role = Checkbox)` | yes: toggleable, Checkbox role |
| B149 | TodoScreen.kt:100 | Today's lesson rows look like tasks but cannot be tapped to start | med | Open Learn or Practice on tap | yes: tap opens the lesson or questions |
| B150 | TodoScreen.kt:144 | Delete uses a ✕ (Close) icon, a bin elsewhere; no undo | low | DeleteOutline and undo | yes: bin icon; "Deleted … Undo" bar for 6 s, outside the list (batch 16) |
| B151 | TodoScreen.kt:77-78 | Team tabs are clickable Text about 40 dp tall, with no Tab role (debug build) | low | 48 dp, `Role.Tab` | yes: 48 dp, Role.Tab, selected state, in a selectableGroup (batch 16) |
| B152 | PlanCard.kt:65 | Task line `maxLines=1` cuts long Hindi chapter names | med | Allow 2 lines | yes: 2 lines |
| B153 | PlanCard.kt:44 | Tasks cannot be tapped to start | low | Tap opens the chapter | yes: learn and practice tasks open their chapter, with a chevron (batch 17) |
| B154 | PlanCard.kt:48 | Hindi says "प्लान बनाओ" but the command is "मेरा प्लान बनाओ" | low | Match the command | yes: "मेरा प्लान बनाओ" (batch 10) |
| B155 | Onboarding.kt:147,152-153 | Hindi card: white on #FF7A00 fading to 78% (about 2.6:1), on the first screen | high | Darker saffron (#B35A00) | yes: #C85A00 |
| B156 | Onboarding.kt:147,153 | English card subtitle: white at 0.9 on #2979FF (about 3.5:1) | med | Darker blue | yes: #1E5FD8 |
| B157 | Onboarding.kt:166 | "सीबीएसई (CBSE)" here, "CBSE" everywhere else | low | One form | yes: CBSE |
| B158 | Onboarding.kt:196 | Class tiles fixed at 128 dp with 22, 28 and 11 sp text; clipped at large font | med | `heightIn(min)`, or scale down | yes: heightIn(min 128 dp); checked at font 1.4× on the OPPO, nothing clipped (batch 6) |
| B159 | Onboarding.kt:207 | Class tagline at 11 sp, `maxLines=1`, ellipsized in a ~70 dp tile | low | Drop it, or use 2 lines | yes: two lines allowed (batch 16) |
| B160 | Onboarding.kt:241 | "Let's start" white on Leaf #1E9E6A, 3.4:1 | med | Darker green | yes: #13804F |
| B161 | Onboarding.kt:256-259 | Avatar: TapCard role Button plus an inner RadioButton role conflict | low | One `selectable(role = RadioButton)` | yes: TapCard takes a role; avatars are radio buttons only (batch 16) |
| B162 | Onboarding.kt:129 | Mascot Anu gets no `lang`, so its description is Hindi on the English UI | low | Pass `lang` | yes: mascot gets lang (batch 9) |
| B163 | Welcome.kt:107,111 | Opening-screen text hard-coded Hindi, not `tr()`, shown to English users | med | Pass `lang` and use `tr()` | yes: tr() on the opening |
| B164 | Welcome.kt:111 | White at 0.85, 14 sp, over Saffron (Brand.kt:29 says no text on it) | med | Move it up onto the indigo, or a scrim | yes: dark pill under the line |
| B165 | Welcome.kt:124-127 | Tour pictures 📚📷🗣️😊 differ from the tab icons they explain | low | Use the tab icons | yes: same as A32 (batch 18) |
| B166 | Welcome.kt:157 | Tour title #FF7A00 on cream, about 2.5:1 | med | Darker tone | yes: #C85A00 |
| B167 | Welcome.kt:172-174 | Next button white on #FF7A00 / #1E88E5 (2.6 and 3.6:1) | med | Darker tones | yes: #C85A00 / #1565C0 |
| B168 | Welcome.kt:164-169 | Tour dots have no "page x of 4" for TalkBack (Onboarding StepDots does) | low | Add a contentDescription | yes: "4 में से पेज 2" |
| B169 | Ui.kt:309,549 | Raw error string plus "मॉडल लोड नहीं हुआ" shown to a child | med | A kind message and a retry | yes: "अनु इस बार शुरू नहीं हो पाया" + what to do; the reason stays small below (batch 6) |
| B170 | Ui.kt:489 | Offline mode: a wall of text, formal "करें/आपके", jargon (MB, मॉडल) | med | Short तुम-voice copy | yes: short तुम-voice copy, no "मॉडल" (batch 6) |
| B171 | Ui.kt:140-170 | The string table uses formal Hindi (करें, पूछें, भेजें, आपकी) in the child's chat; kid screens use तुम | med | Switch to करो, पूछो, भेजो | yes: chat controls in तुम (करो, भेजो, पूछो) |
| B172 | Ui.kt:143 | `S.readAloud` "पढ़कर सुनाइए" means "read it to me", the opposite of "Read aloud practice" | med | "बोलकर पढ़ो" | yes: बोलकर पढ़ो |
| B173 | Ui.kt:611-613 | Chat tiles say "पेज स्कैन करो" and "बोलकर पूछो"; Home says "पेज स्कैन" and "बोलकर पढ़ो" | low | Match Home | yes: "पेज स्कैन" as on Home (batch 9) |
| B174 | Ui.kt:598,615 | Suggestion and tool Surfaces are clickable with no role | low | `role = Role.Button` | yes: role = Button (batch 14) |
| B175 | Ui.kt:124 | "Download हो रहा है" mixes scripts | low | "डाउनलोड हो रहा है" | yes: डाउनलोड |
| B176 | Ui.kt:935 | Trust badge (how sure the answer is) at 12 sp with a 15 dp icon | low | 13–14 sp | yes: 14 sp, 18 dp icon (batch 10) |
| B177 | Ui.kt:986-995 | Source expander has no role or expanded state; null icon | low | Role and stateDescription | yes: role, open/closed state, 18 dp icon (batch 14) |
| B178 | Ui.kt:1227 | NoteBar close: `size(36.dp)` and a null icon contentDescription | high | 48 dp, "Close"/"बंद करो" | yes: 48 dp, बंद करो |
| B179 | Ui.kt:1225 | NoteBar fix button only 44 dp tall | low | 48 dp | yes: 48 dp (batch 9) |
| B180 | Ui.kt:1322-1332 | Timing such as "इसी फ़ोन पर · 2.3 s" in 12 sp under every answer to a child | low | Hide it in kid mode | yes: says where the answer came from, no seconds (batch 15) |
| B181 | Ui.kt:1338 | Speaker says "सुनें"/"पढ़ना रोकें"; ReplayButton says "फिर सुनाओ"/"रोको" | low | One wording | yes: "फिर सुनाओ"/"रोको" as ReplayButton (batch 11) |
| B182 | Ui.kt:1320 | Shared text ends in English "— AnuLM (offline)" in Hindi too | low | `tr()` | yes: बिना इंटरनेट in Hindi |
| B183 | Ui.kt:1527 | Animation WebView fixed at 380 dp, with no loading state or description | low | Spinner and a description | yes: spinner until the engine has played, and a TalkBack description (batch 18) |
| B184 | Ui.kt:1563 | Hands-free status changes are not announced (no liveRegion) | med | `liveRegion = Polite` | yes: liveRegion Polite |
| B185 | Ui.kt:1590 | "Tap the red button" points by colour only, in 12 sp | low | Name the button; bodyMedium | yes: names the "बात खत्म करो" button; bodyMedium (batch 10) |
| B186 | Ui.kt:1540 | "Thinking" state: white icon on amber #F9A825 (about 1.9:1) | low | Darker amber | yes: darker amber B26A00 (batch 9) |
| B187 | Ui.kt:1842 | DemoBar close IconButton is `size(32.dp)` | med | 48 dp | yes: 48 dp |
| B188 | Ui.kt:1844 | Chips in a horizontal scroll get cut at the edge (KidHome:106 calls that "looks broken") | low | FlowRow | yes: FlowRow, chips wrap (batch 15) |
| B189 | Ui.kt:830 | User's photo has a null contentDescription | low | "Your photo" | yes: "तुम्हारी फ़ोटो" (batch 9) |
| B190 | Ui.kt:1437-1438 | "Page set" line and its clear button in 12 sp Caption | low | labelLarge | yes: labelLarge (batch 10) |
| B191 | AnimPlayer.kt:85 | Selected scene chip: white on the subject colour (E65100 is 3.8:1); selected state not exposed | med | Darker fill, `selected` semantics | yes: selected semantics |
| B192 | AnimPlayer.kt:89 | Scene panel forced to a white background in dark mode; fixed 420 dp | low | Themed background, `heightIn` | yes: height from width, themed panel; engine has a dark theme for text, dots and buttons, the picture keeps its white board (dark not yet seen on screen) (batch 19) |
| B193 | AnimPlayer.kt:92-94 | A small-print tip has to explain the engine's unlabelled buttons | low | Label the controls in the engine | yes: फिर से / पीछे / रोको-चलाओ / आगे under the buttons, and as their TalkBack labels (batch 19) |
| B194 | AnimPlayer.kt:57 | Blank while `!kid.loaded` | low | Bar and spinner | yes: LoadingScreen spinner (batch 9) |
| B195 | LearnUi:237, LearnUi:460, WordsScreen:119, LevelCheckScreen:77 | Four different answer-option designs (letters or none, icon or none, radii 18/16) | med | One shared AnswerOption | yes: one AnswerOption (letter circle, 18 dp, Good/Bad, tick or cross, radio role) in all four (batch 21) |
| B196 | LearnUi:111-112 vs WordsScreen:118, LevelCheckScreen:76 | Right/wrong colours differ (#1E9E6A/#C0392B vs #2E7D32/#C62828) | low | Shared Good/Bad tokens | yes: shared Good/Bad tokens (batch 10) |
| B197 | SubjectScreen:121, ProgressScreen:159, TabScreens:127, MemoryScreen:126, TodoScreen:130, ParentsScreen:334 | List-row cards use corner radii 22, 20, 18 and 16 | low | One list-card radius | yes: one ListCardShape (20 dp) in all six (batch 17) |
| B198 | TabScreens:59 vs SubjectScreen:68, ChapterScreen:124, Ui:1850 | Answer-sheet check names and icons differ (Assignment, FactCheck, Grading) | low | One name and one icon | yes: "टेस्ट पेपर" with the Assignment icon everywhere; FactCheck only for copy check (batch 15) |
