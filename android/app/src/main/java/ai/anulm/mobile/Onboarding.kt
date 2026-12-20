package ai.anulm.mobile

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * First launch: language, board, class, then name and avatar. Big buttons, one question a screen, step dots, back.
 * The name is optional; nothing leaves the phone. Classes without packs say "coming soon" but can still be picked
 * (free chat works for every class).
 */
@Composable
fun Onboarding(vm: ChatViewModel, kid: KidViewModel, onDone: (Profile) -> Unit) {
    var step by remember { mutableStateOf(OnboardStep.LANG) }
    var forward by remember { mutableStateOf(true) }
    var p by remember { mutableStateOf(kid.profile) }
    val lang = vm.lang
    val party = rememberCelebrator()
    fun go(s: OnboardStep?) { if (s != null) { forward = s.ordinal > step.ordinal; step = s } }
    androidx.activity.compose.BackHandler(enabled = step.back() != null) { go(step.back()) }

    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(
        if (isDark()) Color(0xFF231B45) else Color(0xFFFFF1D6), MaterialTheme.colorScheme.background)))) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {
            Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                if (step.back() != null) IconButton(onClick = { go(step.back()) }) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, tr(lang, "Back", "पीछे")) }
                else Spacer(Modifier.width(48.dp))
                StepDots(step.ordinal, OnboardStep.entries.size, Modifier.weight(1f), lang)
                Spacer(Modifier.width(48.dp))
            }
            AnimatedContent(step, Modifier.weight(1f), label = "onboard", transitionSpec = {
                (slideInHorizontally(tween(300)) { if (forward) it / 3 else -it / 3 } + fadeIn(tween(300)))
                    .togetherWith(slideOutHorizontally(tween(300)) { if (forward) -it / 3 else it / 3 } + fadeOut(tween(150)))
            }) { s ->
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    when (s) {
                        OnboardStep.LANG -> LangStep(lang, onNext = { go(s.next()) }) { vm.lang = it; go(s.next()) }
                        OnboardStep.BOARD -> BoardStep(lang, p.board) { p = p.copy(board = it); go(s.next()) }
                        OnboardStep.CLASS -> ClassStep(lang, p.classNo, KidCatalog.classesWithPacks(kid.subjects), kid.loaded) { p = p.copy(classNo = it); go(s.next()) }
                        OnboardStep.NAME -> NameStep(lang, p, soon = kid.loaded && p.classNo !in KidCatalog.classesWithPacks(kid.subjects)) { p = it }
                    }
                }
            }
            // C32: the last step's button stays in view under the scrolling page, not below the edge of a 720×1600 phone
            if (step == OnboardStep.NAME) {
                val focus = LocalFocusManager.current
                BigButton("🚀", tr(lang, "Let's start!", "चलो शुरू करो!"), { focus.clearFocus(); party.fire(CelebrateKind.CONFETTI); onDone(p) },
                    Modifier.padding(horizontal = 24.dp, vertical = 10.dp), bg = Color(0xFF13804F), fg = Color.White)   // Leaf with white was 3.4:1
            }
        }
        CelebrationHost(party)
    }
}

@Composable
private fun StepDots(at: Int, n: Int, modifier: Modifier, lang: String) {
    Row(modifier.semantics(mergeDescendants = true) { contentDescription = tr(lang, "Step ${at + 1} of $n", "कदम ${at + 1} / $n") },
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically) {
        for (i in 0 until n) {
            val on = i == at
            val c by animateColorAsState(if (i <= at) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, label = "dot")
            Box(Modifier.height(10.dp).width(if (on) 28.dp else 10.dp).clip(Corner.Pill).background(c))
        }
    }
}

/** अनु waving (Anu.kt), with the step's emoji beside it. */
@Composable
private fun Mascot(emoji: String? = null, lang: String = "hi") {
    Box(Modifier.padding(top = 4.dp, bottom = 8.dp)) {
        Anu(AnuMood.HELLO, Modifier.size(132.dp), lang)
        if (emoji != null) Text(emoji, fontSize = Glyph.XXL, modifier = Modifier.align(Alignment.TopEnd).graphicsLayer { translationX = 24f; translationY = -6f })
    }
}

@Composable
private fun Question(title: String, sub: String? = null) {
    Text(title, style = MaterialTheme.typography.headlineMedium.fit(title), fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
    if (sub != null) { Spacer(Modifier.height(6.dp)); Text(sub, style = MaterialTheme.typography.bodyLarge.fit(sub), textAlign = TextAlign.Center,
        color = MaterialTheme.colorScheme.onSurfaceVariant) }
    Spacer(Modifier.height(24.dp))
}

@Composable
private fun LangStep(lang: String, onNext: () -> Unit, onPick: (String) -> Unit) {
    Mascot(lang = lang)
    Question("नमस्ते! Hello!", "अपनी भाषा चुनो · Choose your language")
    for ((code, big, small, emoji, color) in listOf(
        Five("hi", "हिंदी", "Hindi", "🇮🇳", 0xFFC85A00), Five("en", "English", "अंग्रेज़ी", "🔤", 0xFF1E5FD8))) {
        PickCard(selected = lang == code, color = color, onClick = { onPick(code) }, label = big) {
            Text(emoji, fontSize = Glyph.XXL)
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(big, style = MaterialTheme.typography.headlineSmall.fit(big), fontWeight = FontWeight.Bold, color = Color.White)
                Text(small, style = MaterialTheme.typography.bodyMedium.fit(small), color = Color.White.copy(alpha = 0.9f))
            }
        }
        Spacer(Modifier.height(14.dp))
    }
    // C92: one language is ticked already; a plain "next" goes on with it (no need to tap the ticked card again)
    BigButton("➡️", tr(lang, "Next", "आगे"), onNext)
}

private data class Five(val a: String, val b: String, val c: String, val d: String, val e: Long)

@Composable
private fun BoardStep(lang: String, board: String, onPick: (String) -> Unit) {
    Mascot("🏫", lang)
    Question(tr(lang, "Which board is your school?", "तुम्हारा स्कूल किस बोर्ड का है?"))
    for ((code, en, hi, emoji, color) in listOf(Five(Profile.BOARD_CBSE, "CBSE", "CBSE", "📘", 0xFF5E35B1),
        Five(Profile.BOARD_BIHAR, "Bihar Board", "बिहार बोर्ड", "📗", 0xFF00897B))) {
        val t = tr(lang, en, hi)
        PickCard(selected = board == code, color = color, onClick = { onPick(code) }, label = t) {
            Text(emoji, fontSize = Glyph.XXL); Spacer(Modifier.width(16.dp))
            Text(t, style = MaterialTheme.typography.headlineSmall.fit(t), fontWeight = FontWeight.Bold, color = Color.White, modifier = Modifier.weight(1f))
        }
        Spacer(Modifier.height(14.dp))
    }
}

@Composable
private fun ClassStep(lang: String, cls: Int, ready: Set<Int>, loaded: Boolean, onPick: (Int) -> Unit) {
    Mascot("🎒", lang)
    Question(tr(lang, "Which class are you in?", "तुम किस कक्षा में हो?"))
    ClassGrid(lang, cls, ready, loaded, onPick)
}

/**
 * Classes 1-12 as big coloured tiles, the chosen one ringed. A class with no chapters on the phone says "soon" (once
 * [loaded], so nothing flickers at start) but can still be picked. Used by onboarding and Settings.
 */
@Composable
fun ClassGrid(lang: String, cls: Int, ready: Set<Int>, loaded: Boolean, onPick: (Int) -> Unit) {
    Grid(Profile.CLASSES.toList(), columns = 4, gap = 10.dp) { c, m ->
        val soon = loaded && c !in ready
        val look = ClassArt.of(c)
        val words = tr(lang, look.en, look.hi)
        val t = tr(lang, "Class $c", "कक्षा $c")
        // a fixed height, not a ratio: on the narrower onboarding page a ratio cut the bottom line in half
        // B158: grows with a large font instead of clipping; the intrinsic height keeps fillMaxSize inside from taking the whole sheet
        TapCard({ onPick(c) }, m.height(IntrinsicSize.Min).heightIn(min = 128.dp),
            color = Color(look.color), shape = Corner.XL,
            label = "$t, $words" + if (soon) tr(lang, ", coming soon", ", जल्द आ रही है") else "") {
            Box(Modifier.fillMaxSize().background(look.brush)) {
                // the class's picture, large and faint behind, as on the subject cards
                Text(look.emoji, fontSize = Glyph.Hero, modifier = Modifier.align(Alignment.BottomEnd).offset(x = 14.dp, y = 12.dp).alpha(0.22f))
                // C89: the same room for the "soon" band on every tile, so the numbers of a row line up
                Column(Modifier.fillMaxSize().padding(start = 6.dp, end = 6.dp, top = 6.dp, bottom = 22.dp)
                    .then(if (cls == c) Modifier.border(3.dp, Color.White, Corner.L) else Modifier)
                    .semantics { selected = cls == c }.padding(horizontal = 2.dp, vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Text(look.emoji, fontSize = Glyph.M, lineHeight = 26.sp)
                    Text("$c", style = MaterialTheme.typography.headlineMedium.copy(lineHeight = 30.sp), fontWeight = FontWeight.Black, color = Color.White)
                    // B159; C89: two lines kept on every tile, so a row is one height
                    Text(words, style = MaterialTheme.typography.labelSmall.fit(words), color = Color.White, fontWeight = FontWeight.SemiBold,
                        minLines = 2, maxLines = 2, lineHeight = 14.sp, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                }
                // "soon" as a band along the bottom, clear of the picture and the number
                if (soon) Text(tr(lang, "soon", "जल्द"), style = MaterialTheme.typography.labelSmall.fit(tr(lang, "soon", "जल्द")), fontWeight = FontWeight.Bold,
                    color = Color.White, textAlign = TextAlign.Center,
                    modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(Color.Black.copy(alpha = 0.22f)))
            }
        }
    }
    Spacer(Modifier.height(12.dp))
    val note = tr(lang, "Classes marked \"soon\" have no chapters yet, but you can ask anything.",
        "\"जल्द\" वाली कक्षाओं के अध्याय अभी नहीं हैं, पर कुछ भी पूछो।")
    Text(note, style = MaterialTheme.typography.bodySmall.fit(note), color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth())
}

@Composable
private fun NameStep(lang: String, p: Profile, soon: Boolean, onChange: (Profile) -> Unit) {
    val focus = LocalFocusManager.current
    // C93: अनु asks the question; the chosen buddy shows small beside the name
    Mascot(lang = lang)
    Question(tr(lang, "What should I call you?", "मैं तुम्हें क्या बुलाऊँ?"), tr(lang, "Your name stays on this phone.", "तुम्हारा नाम इसी फ़ोन पर रहता है।"))
    if (soon) {
        // C33: a class with no chapters yet is said once, before the child lands on an empty home
        val t = tr(lang, "Class ${p.classNo} chapters are not here yet, but you can ask anything. To pick another class, tap ←.",
            "कक्षा ${p.classNo} के अध्याय अभी नहीं आए हैं, पर कुछ भी पूछना हो तो पूछो। दूसरी कक्षा चुननी है तो ← दबाओ।")
        Text(t, style = MaterialTheme.typography.bodyMedium.fit(t), textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 14.dp))
    }
    OutlinedTextField(p.name, { onChange(p.copy(name = it.take(Profile.NAME_MAX + 5))) }, Modifier.fillMaxWidth(),
        leadingIcon = { AvatarBubble(p.avatar, 36.dp, lang = lang) },
        label = { Text(tr(lang, "Name (you can skip)", "नाम (चाहो तो छोड़ दो)")) }, singleLine = true,
        textStyle = MaterialTheme.typography.titleMedium.fit(p.name + "अ"), shape = Corner.L,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }))
    Spacer(Modifier.height(18.dp))
    val who = tr(lang, "Boy or girl?", "लड़का या लड़की?")
    Text(who, style = MaterialTheme.typography.titleMedium.fit(who), fontWeight = FontWeight.Bold, modifier = Modifier.fillMaxWidth())
    Spacer(Modifier.height(10.dp))
    Choice(genders(lang), p.gender) { onChange(p.copy(gender = it)) }
    Spacer(Modifier.height(18.dp))
    val pick = tr(lang, "Pick your buddy", "अपना साथी चुनो")
    Text(pick, style = MaterialTheme.typography.titleMedium.fit(pick), fontWeight = FontWeight.Bold, modifier = Modifier.fillMaxWidth())
    Spacer(Modifier.height(10.dp))
    AvatarPicker(p.avatar, lang) { onChange(p.copy(avatar = it)) }
    // A31: no "Skip the name" at the bottom edge: it did what "Let's start!" does, and the field already says the name can be left out
    Spacer(Modifier.height(16.dp))
}

/** Twelve avatars in a grid; the chosen one has a ring and grows a little. */
@Composable
fun AvatarPicker(selected: Int, lang: String, onPick: (Int) -> Unit) {
    Grid(Avatars.ALL.indices.toList(), columns = 4, gap = 10.dp) { i, m ->
        val on = i == selected
        val a = Avatars.of(i)
        val s by androidx.compose.animation.core.animateFloatAsState(if (on) 1.08f else 1f, label = "av")
        Box(m.aspectRatio(1f), contentAlignment = Alignment.Center) {
            TapCard({ onPick(i) }, Modifier.fillMaxSize().graphicsLayer { scaleX = s; scaleY = s }, color = Color(a.color), shape = CircleShape,
                label = tr(lang, a.en, a.hi), role = Role.RadioButton) {
                Box(Modifier.fillMaxSize().then(if (on) Modifier.border(4.dp, MaterialTheme.colorScheme.onBackground, CircleShape) else Modifier)
                    .semantics { this.selected = on }, contentAlignment = Alignment.Center) { Text(a.emoji, fontSize = Glyph.XL) }
            }
        }
    }
}

/** A big coloured choice card; the chosen one has a white ring and a tick. */
@Composable
private fun PickCard(selected: Boolean, color: Long, onClick: () -> Unit, label: String, content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit) {
    TapCard(onClick, Modifier.fillMaxWidth(), brush = Brush.horizontalGradient(listOf(Color(color), Color(color).copy(alpha = 0.78f))),
        shape = Corner.XL, label = label) {
        Row(Modifier.fillMaxWidth().heightIn(min = 84.dp)
            .then(if (selected) Modifier.border(3.dp, Color.White, Corner.XL) else Modifier)
            .semantics { this.selected = selected }
            .padding(horizontal = 20.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            content()
            if (selected) Text("✓", color = Color.White, fontSize = Glyph.L, fontWeight = FontWeight.Bold)
        }
    }
}
