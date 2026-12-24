package ai.anulm.mobile

import ai.anulm.study.DeviceEvents
import ai.anulm.study.EventsView
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp

/** The child's settings: name, avatar, board, class and language; changes save at once. Also: the welcome again,
 *  and the full assistant chat. Everything stays on this phone. */
@Composable
fun SettingsScreen(vm: ChatViewModel, kid: KidViewModel) {
    val lang = vm.lang
    val p = kid.profile
    var name by remember { mutableStateOf(p.name) }
    val focus = LocalFocusManager.current
    fun save(np: Profile) = kid.save(np)
    var activity by remember { mutableStateOf(false) }
    if (activity) {
        val ctx = androidx.compose.ui.platform.LocalContext.current
        EventsView(DeviceEvents.get(ctx).file, lang, onClose = { activity = false }, onShare = { shareActivity(ctx, lang) })
        return
    }

    Column(Modifier.fillMaxSize()) {
        KidTopBar(tr(lang, "Settings", "सेटिंग्स"), lang, onBack = { save(kid.profile.copy(name = name)); kid.back() }, icon = androidx.compose.material.icons.Icons.Rounded.Settings,
            say = tr(lang, "Settings: your name, class, language, voice speed and reminders.", "सेटिंग्स: तुम्हारा नाम, कक्षा, भाषा, आवाज़ की रफ़्तार और याद दिलाना।"))
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp)) {
            // A29: the settings in five groups (me, look, voice, reminder, more), each a card, instead of one long list
            SettingsGroup("👤", tr(lang, "Me", "मैं")) {
                Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    AvatarBubble(p.avatar, 72.dp, lang = lang)
                    Spacer(Modifier.width(14.dp))
                    OutlinedTextField(name, { name = it.take(Profile.NAME_MAX + 5); save(kid.profile.copy(name = name)) }, Modifier.weight(1f),
                        label = { Text(tr(lang, "Name", "नाम")) }, singleLine = true, shape = Corner.M,
                        textStyle = MaterialTheme.typography.titleMedium.fit(name + "अ"),
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { focus.clearFocus(); save(kid.profile.copy(name = name)) }))
                }
                GroupLabel(tr(lang, "Boy or girl?", "लड़का या लड़की?"))
                Choice(genders(lang), p.gender) { save(kid.profile.copy(gender = it, name = name)) }
                GroupLabel(tr(lang, "My buddy", "मेरा साथी"))
                AvatarPicker(p.avatar, lang) { save(kid.profile.copy(avatar = it, name = name)) }
                GroupLabel(tr(lang, "Class", "कक्षा"))
                ClassGrid(lang, p.classNo, KidCatalog.classesWithPacks(kid.subjects), kid.loaded) { save(kid.profile.copy(classNo = it, name = name)) }
                GroupLabel(tr(lang, "Board", "बोर्ड"))
                Choice(listOf(Profile.BOARD_CBSE to "CBSE", Profile.BOARD_BIHAR to tr(lang, "Bihar Board", "बिहार बोर्ड")), p.board) { save(kid.profile.copy(board = it, name = name)) }
            }
            SettingsGroup("🎨", tr(lang, "Language and look", "भाषा और रंग-रूप")) {
                GroupLabel(tr(lang, "Language", "भाषा"))
                Choice(listOf("hi" to "हिंदी", "en" to "English"), lang) { vm.lang = it }
                GroupLabel(tr(lang, "Look", "रंग-रूप"))
                Choice(listOf(Profile.LOOK_BRIGHT to tr(lang, "☀️ Bright", "☀️ उजला"), Profile.LOOK_DARK to tr(lang, "🌙 Dark", "🌙 गहरा"),
                    Profile.LOOK_PHONE to tr(lang, "📱 Same as phone", "📱 फ़ोन जैसा")), p.look) { save(kid.profile.copy(look = it, name = name)) }
                GroupLabel(tr(lang, "Effects", "चमक-दमक"))
                Choice(listOf(Lite.AUTO to tr(lang, "📱 Auto", "📱 अपने-आप"), Lite.OFF to tr(lang, "✨ Full", "✨ पूरी"),
                    Lite.ON to tr(lang, "🍃 Lite", "🍃 हल्की")), p.effects) { save(kid.profile.copy(effects = it, name = name)) }
                val en = tr(lang, "Lite: no moving pictures or shadows, for slow phones. Auto picks it on a slow phone.",
                    "हल्की: चलती तस्वीरें और परछाईं बंद, धीमे फ़ोन के लिए। धीमे फ़ोन पर यह अपने-आप चुना जाता है।")
                Text(en, style = MaterialTheme.typography.bodySmall.fit(en), color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp))
                GroupLabel(tr(lang, "Sounds for right and wrong", "सही-गलत की आवाज़"))
                Choice(listOf("on" to tr(lang, "🔔 On", "🔔 चालू"), "off" to tr(lang, "🔕 Off", "🔕 बंद")),
                    if (p.sounds) "on" else "off") { save(kid.profile.copy(sounds = it == "on", name = name)) }
            }
            SettingsGroup("🔊", tr(lang, "Anu's voice and answers", "अनु की आवाज़ और जवाब")) {
                GroupLabel(tr(lang, "Read answers aloud", "जवाब बोलकर सुनाओ"))
                Choice(listOf("on" to tr(lang, "🔊 Always", "🔊 हमेशा"), "off" to tr(lang, "Only when I speak", "जब मैं बोलूँ")),
                    if (p.readAloud) "on" else "off") { save(kid.profile.copy(readAloud = it == "on", name = name)) }
                GroupLabel(tr(lang, "How I like answers", "जवाब कैसे चाहिए"))
                // C19: "कदम से" fits one line, like "पूरा" and "छोटा" ("कदम-कदम" left its emoji on a line of its own)
                Choice(listOf(LearnStyle.FULL to tr(lang, "📖 Full", "📖 पूरा"), LearnStyle.SHORT to tr(lang, "⚡ Short", "⚡ छोटा"),
                    LearnStyle.STEPS to tr(lang, "🪜 Steps", "🪜 कदम से")), p.learnStyle) { save(kid.profile.copy(learnStyle = it, name = name)) }
                GroupLabel(tr(lang, "Whose voice", "किसकी आवाज़"))
                // C20: while अनु's voice files are not on the phone, her chips say so and the phone's voice, the one that
                // reads, shows as chosen
                val anuHere = vm.speaker.anuVoiceHere()
                val missing = if (anuHere) null else tr(lang, "(not on this phone)", "(इस फ़ोन पर नहीं)")
                // the automatic voice (Pawan, 21 Dec): अनु's where this phone keeps up with her, else the phone's (AutoVoice).
                // "ऑटो", not "अपने-आप": four chips on a 720 px phone cut it to "अपने-आ"
                Choice(listOf(Profile.VOICE_AUTO to tr(lang, "⚡ Auto", "⚡ ऑटो"), Profile.VOICE_ANU to tr(lang, "🌸 Anu", "🌸 अनु"),
                    Profile.VOICE_ANU2 to tr(lang, "🌼 Anu 2", "🌼 अनु 2"), Profile.VOICE_PHONE to tr(lang, "📱 Phone's", "📱 फ़ोन की")),
                    if (anuHere || p.voice == Profile.VOICE_AUTO) p.voice else Profile.VOICE_PHONE,
                    notes = if (missing == null) emptyMap() else mapOf(Profile.VOICE_ANU to missing, Profile.VOICE_ANU2 to missing)) { v ->
                    save(kid.profile.copy(voice = v, name = name))
                    vm.speaker.voice = v
                    // a sample in the new voice (the phone's says it while अनु's is still loading)
                    vm.speaker.speak(SCREEN_SPEECH, tr(lang, "Hello! This is how I sound.", "नमस्ते! मेरी आवाज़ ऐसी है।"), lang)
                }
                if (p.voice == Profile.VOICE_AUTO) {
                    val keeps = vm.speaker.speed.anuKeepsUp()
                    val an = when {
                        !anuHere -> tr(lang, "Anu's own voice is not on this phone, so the phone's voice reads.",
                            "अनु की अपनी आवाज़ इस फ़ोन पर नहीं है, इसलिए फ़ोन की आवाज़ पढ़ती है।")
                        keeps == true -> tr(lang, "This phone is fast enough for Anu's own voice, so she reads.",
                            "यह फ़ोन अनु की अपनी आवाज़ के लिए काफ़ी तेज़ है, इसलिए अनु की आवाज़ पढ़ती है।")
                        keeps == false -> tr(lang, "On this phone Anu's own voice would start late and pause, so the phone's voice reads. It starts at once.",
                            "इस फ़ोन पर अनु की अपनी आवाज़ देर से शुरू होती और रुक-रुक कर बोलती, इसलिए फ़ोन की आवाज़ पढ़ती है। वह तुरंत बोलती है।")
                        else -> tr(lang, "Checking how fast this phone is; the phone's voice reads meanwhile.",
                            "देख रही हूँ कि यह फ़ोन कितना तेज़ है; तब तक फ़ोन की आवाज़ पढ़ती है।")
                    }
                    Text(an, style = MaterialTheme.typography.bodySmall.fit(an), color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp))
                }
                if ((p.voice == Profile.VOICE_ANU || p.voice == Profile.VOICE_ANU2) && !anuHere) {
                    val vn = tr(lang, "Anu's own voice is not on this phone yet, so the phone's voice reads for now.",
                        "अनु की अपनी आवाज़ अभी इस फ़ोन पर नहीं है, इसलिए अभी फ़ोन की आवाज़ पढ़ती है।")
                    Text(vn, style = MaterialTheme.typography.bodySmall.fit(vn), color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp))
                    val vd = vm.voiceDownload
                    if (vd.startsWith("error: ")) Text(vd.removePrefix("error: "), style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 6.dp))
                    androidx.compose.material3.Button({ vm.getVoice() }, Modifier.fillMaxWidth().padding(top = 8.dp), enabled = !vd.endsWith("%")) {
                        Text(if (vd.endsWith("%")) tr(lang, "Anu's voice is coming… $vd", "अनु की आवाज़ आ रही है… $vd")
                             else tr(lang, "Get Anu's voice (148 MB)", "अनु की आवाज़ डाउनलोड करो (148 MB)"))
                    }
                }
                // which of the phone's own voices reads, while the phone's voice is the one reading (Pawan, 23 Dec)
                if (p.voice == Profile.VOICE_PHONE || !anuHere || (p.voice == Profile.VOICE_AUTO && vm.speaker.speed.anuKeepsUp() != true))
                    PhoneVoicePicker(vm, kid, lang) { save(it.copy(name = name)) }
                GroupLabel(tr(lang, "Voice speed", "आवाज़ की रफ़्तार"))
                Choice(listOf(Profile.SPEED_SLOW to tr(lang, "🐢 Slow", "🐢 धीमी"), Profile.SPEED_NORMAL to tr(lang, "🚶 Normal", "🚶 सामान्य"),
                    Profile.SPEED_FAST to tr(lang, "🐇 Fast", "🐇 तेज़")), p.speed()) { sp ->
                    save(kid.profile.copy(voiceSpeed = sp, name = name))
                    // a sample at the new speed, so the child hears the difference at once
                    vm.speaker.rate = kid.profile.copy(voiceSpeed = sp).speechRate()
                    vm.speaker.speak(SCREEN_SPEECH, tr(lang, "I will read like this.", "मैं ऐसे पढ़कर सुनाऊँगी।"), lang)
                }
            }
            SettingsGroup("🔔", tr(lang, "Study reminder", "पढ़ाई की याद")) {
                Spacer(Modifier.height(14.dp))   // no label under the heading here: the heading says it
                val ctx = androidx.compose.ui.platform.LocalContext.current
                fun remind(on: Boolean, hour: Int = p.reminderHour) {
                    save(kid.profile.copy(studyReminder = on, reminderHour = hour, name = name)); StudyReminder.sync(ctx, on, hour)
                }
                var wantHour by remember { mutableStateOf(p.reminderHour) }
                val ask = androidx.activity.compose.rememberLauncherForActivityResult(
                    androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) { granted -> remind(granted, wantHour) }
                // off, or on at the child's hour: one row, so turning it on and picking the time is one tap
                Choice(listOf("16" to tr(lang, "4 pm", "4 बजे"), "17" to tr(lang, "5 pm", "5 बजे"),
                    "19" to tr(lang, "7 pm", "7 बजे"), "off" to tr(lang, "Off", "बंद")),
                    if (p.studyReminder) p.reminderHour.toString() else "off") { v ->
                    val hour = v.toIntOrNull()
                    val needsAsk = hour != null && android.os.Build.VERSION.SDK_INT >= 33 && androidx.core.content.ContextCompat.checkSelfPermission(ctx,
                        android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED
                    if (hour != null) wantHour = hour
                    if (needsAsk) ask.launch(android.Manifest.permission.POST_NOTIFICATIONS) else remind(hour != null, hour ?: p.reminderHour)
                }
                val rn = tr(lang, "Every evening, only on days you have not studied yet. It tells you your streak or your goal.",
                    "रोज़ शाम, सिर्फ़ उन दिनों जब तुमने अभी पढ़ाई नहीं की। उसमें तुम्हारी लगातार पढ़ाई या लक्ष्य की याद होगी।")
                Text(rn, style = MaterialTheme.typography.bodySmall.fit(rn), color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp))
            }

            SectionTitle(tr(lang, "More", "और"))
            if (TextModels.gemmaBuilt) {
                BigButton("🧪", tr(lang, "Models: AnuLM or Gemma", "मॉडल: AnuLM या Gemma"), { save(kid.profile.copy(name = name)); kid.go(Route.Models) },
                    bg = soft(0xFF5C6BC0), fg = onSoft(0xFF5C6BC0),
                    sub = tr(lang, "Download, check space and memory, switch and try (test app).", "डाउनलोड, जगह और मेमोरी की जाँच, बदलो और आज़माओ (टेस्ट ऐप)।"))
                Spacer(Modifier.height(10.dp))
            }
            BigButton("👪", tr(lang, "For grown-ups", "बड़ों के लिए"), { save(kid.profile.copy(name = name)); kid.go(Route.Parents) },
                bg = soft(0xFF00897B), fg = onSoft(0xFF00897B),
                sub = tr(lang, "What the app knows about your child: see, add, change, remove.", "ऐप बच्चे के बारे में क्या जानता है: देखें, जोड़ें, बदलें, हटाएँ।"))
            Spacer(Modifier.height(10.dp))
            BigButton("🧠", tr(lang, "What Anu remembers", "अनु को क्या याद है"), { save(kid.profile.copy(name = name)); kid.go(Route.Memory) },
                bg = soft(0xFF7E57C2), fg = onSoft(0xFF7E57C2),
                sub = tr(lang, "See and delete what you told me and your study diary.", "तुम्हारी बताई बातें और पढ़ाई की डायरी देखो और मिटाओ।"))
            Spacer(Modifier.height(10.dp))
            BigButton("📋", tr(lang, "Activity on this phone", "इस फ़ोन की गतिविधि"), { save(kid.profile.copy(name = name)); activity = true },
                bg = MaterialTheme.colorScheme.surfaceContainerHigh, fg = MaterialTheme.colorScheme.onSurface,
                sub = tr(lang, "What the app did: class, chapters, timings. Not your questions.", "ऐप ने क्या किया: कक्षा, अध्याय, समय। तुम्हारे सवाल नहीं।"))
            Spacer(Modifier.height(10.dp))
            BigButton("🧭", tr(lang, "Tour of the app", "ऐप का टूर"), { save(kid.profile.copy(name = name)); kid.go(Route.Home); kid.showTour = true },
                bg = MaterialTheme.colorScheme.surfaceContainerHigh, fg = MaterialTheme.colorScheme.onSurface,
                sub = tr(lang, "What each tab at the bottom is for.", "नीचे के हर टैब में क्या है।"))
            Spacer(Modifier.height(10.dp))
            BigButton("👋", tr(lang, "Show the welcome again", "स्वागत फिर से दिखाओ"), { save(kid.profile.copy(name = name)); kid.redoOnboarding() },
                bg = MaterialTheme.colorScheme.surfaceContainerHigh, fg = MaterialTheme.colorScheme.onSurface,
                sub = tr(lang, "Nothing is deleted: stars and progress stay.", "कुछ नहीं मिटता: सितारे और प्रगति बने रहते हैं।"))
            Spacer(Modifier.height(10.dp))
            // information, not a button: a card that looked tappable but did nothing
            Row(Modifier.fillMaxWidth().clip(Corner.XL).background(soft(0xFF43A047)).padding(horizontal = 18.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Text("🔒", fontSize = Glyph.L); Spacer(Modifier.width(14.dp))
                Column {
                    val head = tr(lang, "Everything stays on this phone", "सब कुछ इसी फ़ोन पर रहता है")
                    Text(head, style = MaterialTheme.typography.titleMedium.fit(head), color = onSoft(0xFF43A047), fontWeight = FontWeight.Bold)
                    val sub = tr(lang, "Your name, buddy, questions and progress are never sent anywhere.", "तुम्हारा नाम, साथी, सवाल और प्रगति कहीं नहीं भेजे जाते।")
                    Text(sub, style = MaterialTheme.typography.bodySmall.fit(sub), color = onSoft(0xFF43A047))
                }
            }
            Spacer(Modifier.height(24.dp))
            Spacer(Modifier.navigationBarsPadding())
        }
    }
}

/** A29: one group of settings, a card with an emoji and a heading. */
@Composable
private fun SettingsGroup(emoji: String, title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.padding(top = 14.dp).fillMaxWidth().clip(ListCardShape).background(MaterialTheme.colorScheme.surfaceContainerLowest)
        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, ListCardShape).padding(16.dp)) {
        Row(Modifier.semantics(mergeDescendants = true) { heading() }, verticalAlignment = Alignment.CenterVertically) {
            Text(emoji, fontSize = Glyph.M, modifier = Modifier.clearAndSetSemantics {}); Spacer(Modifier.width(10.dp))
            Text(title, style = MaterialTheme.typography.titleLarge.fit(title), fontWeight = FontWeight.Bold)
        }
        content()
    }
}

/** A setting's name inside a [SettingsGroup]. */
@Composable
private fun GroupLabel(text: String) {
    Text(text, style = MaterialTheme.typography.titleSmall.fit(text), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 16.dp, bottom = 8.dp).semantics { heading() })
}

/** C57: the optional boy / girl choice (onboarding and settings); only the Hindi verbs to the child follow it. */
internal fun genders(lang: String) = listOf(Profile.GENDER_M to tr(lang, "Boy", "लड़का"), Profile.GENDER_F to tr(lang, "Girl", "लड़की"),
    "" to tr(lang, "Rather not say", "नहीं बताना"))

/** A row of big pills, one chosen. */
@Composable
internal fun Choice(options: List<Pair<String, String>>, chosen: String, notes: Map<String, String> = emptyMap(), onPick: (String) -> Unit) {
    // a long label ("🪜 कदम-दर-कदम") takes two lines and the row keeps one height: with one line only the OPPO
    // showed just the icon of the chosen chip
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for ((key, label) in options) {
            val on = key == chosen
            val note = notes[key]
            TapCard({ onPick(key) }, Modifier.weight(1f).fillMaxHeight(), color = if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerLow,
                shape = Corner.L, label = if (note == null) label else "$label $note") {
                Box(Modifier.fillMaxSize().heightIn(min = 52.dp).semantics { selected = on }
                    .then(if (!on) Modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant, Corner.L) else Modifier)
                    .padding(horizontal = 6.dp),
                    contentAlignment = Alignment.Center) {
                    val fg = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        // C19: the emoji stays with its first word (a no-break space) when the label has another space to
                        // wrap at ("📱 फ़ोन / जैसा"), not on a line of its own
                        Text(if (label.count { it == ' ' } > 1) label.replaceFirst(' ', '\u00A0') else label, style = MaterialTheme.typography.titleMedium.fit(label), fontWeight = FontWeight.Bold, color = fg, maxLines = 2, textAlign = TextAlign.Center)
                        if (note != null) Text(note, style = MaterialTheme.typography.bodySmall.fit(note), color = fg, maxLines = 2, textAlign = TextAlign.Center)
                    }
                }
            }
        }
    }
}

/** Sends the event log (ids, timings, error class names; never what the child typed or said) through the share sheet,
 *  which the person picks the app for. Written to cache/share, served by the app's FileProvider. */
private fun shareActivity(ctx: android.content.Context, lang: String) {
    val dir = java.io.File(ctx.cacheDir, "share").apply { mkdirs() }
    val f = java.io.File(dir, "anulm-activity.jsonl")
    f.writeText("# AnuLM ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}), Android ${android.os.Build.VERSION.RELEASE}\n" +
        DeviceEvents.get(ctx).file.export())
    val uri = androidx.core.content.FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", f)
    val send = android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain")
        .putExtra(android.content.Intent.EXTRA_STREAM, uri).addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
    ctx.startActivity(android.content.Intent.createChooser(send, tr(lang, "Share activity", "गतिविधि भेजें")))
}
