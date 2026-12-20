package ai.anulm.mobile

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

private const val BASICS_TONE = 0xFF00796B
private const val BASICS_SPEECH = -42L

private fun Basics.Skill.name(lang: String) = tr(lang, en, hi)
private fun Basics.Text2.of(lang: String) = tr(lang, en, hi)

/** "बुनियाद": the skills the level check found to make strong, in order, with the next one marked (Basics.kt). */
@Composable
fun BasicsPathScreen(vm: ChatViewModel, kid: KidViewModel) {
    val lang = vm.lang
    val path = kid.basicsPath; val next = kid.basicsNext
    Column(Modifier.fillMaxSize()) {
        KidTopBar(tr(lang, "My basics", "मेरी बुनियाद"), lang, onBack = { kid.back() }, emoji = "🧱")
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            val lead = when {
                path.isEmpty() -> tr(lang, "First a few quick questions, so I know where to start.", "पहले कुछ छोटे सवाल, ताकि पता चले कहाँ से शुरू करें।")
                next == null -> tr(lang, "All your basics are strong. Well done!", "तुम्हारी पूरी बुनियाद पक्की है। शाबाश!")
                else -> tr(lang, "One small step at a time, and your class chapters get easy.", "एक-एक छोटा कदम, फिर कक्षा के अध्याय आसान लगेंगे।")
            }
            Text(lead, Modifier.padding(vertical = 10.dp), style = MaterialTheme.typography.bodyLarge.fit(lead), color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (path.isEmpty()) BigButton("📏", tr(lang, "My maths level", "मेरा गणित का स्तर"), { kid.go(Route.LevelCheck) }, bg = Color(BASICS_TONE), fg = Color.White)
            for (s in path) {
                val now = s == next; val done = s.id in kid.basicsPassed
                BigButton(if (done) "✅" else s.emoji, s.name(lang), { kid.go(Route.Basics(s.id)) }, Modifier.padding(vertical = 5.dp),
                    bg = if (now) Color(BASICS_TONE) else MaterialTheme.colorScheme.surfaceContainerHigh, fg = if (now) Color.White else MaterialTheme.colorScheme.onSurface,
                    sub = if (done) tr(lang, "Strong · play again any time", "पक्का · जब चाहो फिर खेलो") else if (now) tr(lang, "Start here · 5 questions", "यहाँ से शुरू करो · 5 सवाल") else null)
            }
            Spacer(Modifier.height(16.dp).navigationBarsPadding())
        }
    }
}

/** One skill: a worked example, then [Basics.ROUND] questions; a slip shows that question's own steps. */
@Composable
fun BasicsScreen(vm: ChatViewModel, kid: KidViewModel, id: String) {
    val skill = Basics.skill(id) ?: return BasicsPathScreen(vm, kid)
    val lang = vm.lang
    val speaker = LocalReplay.current
    var round by remember { mutableIntStateOf(0) }
    var n by remember(round) { mutableIntStateOf(-1) }              // -1: the worked example
    var right by remember(round) { mutableIntStateOf(0) }
    var picked by remember(round) { mutableStateOf<String?>(null) }
    val tasks = remember(round) {
        val seen = HashSet<String>()
        List(Basics.ROUND + 1) { i -> Basics.task(skill, seen = seen, story = i > Basics.ROUND - Basics.STORIES).also { seen.add(it.item.q) } }
    }
    if (n >= Basics.ROUND) {
        val ok = right >= Basics.PASS
        LaunchedEffect(round) { kid.basicsFinished(skill.id, right) }
        BasicsDone(skill, right, ok, kid.basicsNext?.takeIf { it != skill }, lang, onNext = { kid.replace(Route.Basics(it)) }, onAgain = { round++ }, onHome = { kid.go(Route.Home) })
        return
    }
    val t = tasks[n + 1]
    val steps = t.steps.map { it.of(lang) }
    val q = tr(lang, t.item.q, t.item.qHi)
    val example = n < 0
    val slip = picked != null && picked != t.item.answer
    LaunchedEffect(round, n) { speaker?.speak(BASICS_SPEECH, if (example) (listOf(q) + steps).joinToString("\n") else q, lang) }
    LaunchedEffect(picked) {
        if (picked == null) return@LaunchedEffect
        kid.skills.answered("basics:${skill.id}", !slip)
        if (slip) speaker?.speak(BASICS_SPEECH, steps.joinToString("\n"), lang)
        else { right++; delay(1200); picked = null; n++ }
    }
    Column(Modifier.fillMaxSize()) {
        KidTopBar(skill.name(lang), lang, onBack = { kid.back() }, emoji = skill.emoji, say = if (example || slip) (listOf(q) + steps).joinToString("\n") else q)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            FillBar((n + 1f) / (Basics.ROUND + 1), Color(BASICS_TONE), Modifier.fillMaxWidth().padding(vertical = 8.dp), track = soft(BASICS_TONE))
            if (example) {
                val head = tr(lang, "See how it's done", "देखो, ऐसे करते हैं")
                Text(head, Modifier.padding(top = 6.dp), style = MaterialTheme.typography.titleLarge.fit(head), fontWeight = FontWeight.Bold)
                Column(Modifier.fillMaxWidth().padding(vertical = 14.dp).clip(Corner.XL).background(soft(BASICS_TONE)).padding(22.dp)) {
                    Text(q, style = MaterialTheme.typography.headlineMedium.fit(q), fontWeight = FontWeight.Bold, color = onSoft(BASICS_TONE))
                }
                Steps(steps)
                BigButton("💪", tr(lang, "My turn", "अब मेरी बारी"), { picked = null; n = 0 }, bg = Color(BASICS_TONE), fg = Color.White)
            } else {
                ChoiceQuestion(vm, t.item, picked, BASICS_TONE) { if (picked == null) picked = it }
                if (slip) {
                    val head = tr(lang, "Almost! Let's see the steps.", "बस थोड़ा सा रह गया! कदम देखते हैं।")
                    Text(head, Modifier.padding(top = 14.dp).semantics { liveRegion = LiveRegionMode.Polite }, style = MaterialTheme.typography.titleMedium.fit(head), fontWeight = FontWeight.Bold)
                    Steps(steps)
                    BigButton("➡️", tr(lang, "Next", "आगे"), { speaker?.stop(); picked = null; n++ }, bg = Color(BASICS_TONE), fg = Color.White)
                }
            }
            Spacer(Modifier.height(16.dp).navigationBarsPadding())
        }
    }
}

@Composable
private fun Steps(steps: List<String>) = Column(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
    steps.forEachIndexed { i, s ->
        Row(Modifier.fillMaxWidth().heightIn(min = 44.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("${i + 1}", Modifier.width(32.dp), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = onSoft(BASICS_TONE))
            Text(s, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium.fit(s))
        }
    }
}

@Composable
private fun BasicsDone(s: Basics.Skill, right: Int, ok: Boolean, next: Basics.Skill?, lang: String, onNext: (String) -> Unit, onAgain: () -> Unit, onHome: () -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.height(40.dp))
        Anu(if (ok) AnuMood.CHEER else AnuMood.HELLO, Modifier.size(140.dp), lang)
        val head = if (ok) tr(lang, "${s.en}: strong!", "${s.hi}: पक्का!") else tr(lang, "Good try! Once more and it will stick.", "अच्छी कोशिश! एक बार और, फिर पक्का हो जाएगा।")
        Text(head, Modifier.padding(top = 12.dp), style = MaterialTheme.typography.headlineSmall.fit(head), fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        val sub = tr(lang, "$right of ${Basics.ROUND} right", "${Basics.ROUND} में से $right सही")
        Text(sub, Modifier.padding(top = 6.dp, bottom = 24.dp), style = MaterialTheme.typography.titleMedium.fit(sub), color = MaterialTheme.colorScheme.onSurfaceVariant)
        val quiet = MaterialTheme.colorScheme.surfaceContainerHigh; val ink = MaterialTheme.colorScheme.onSurface
        if (ok && next != null) BigButton(next.emoji, tr(lang, "Next: ${next.en}", "अगला: ${next.hi}"), { onNext(next.id) }, bg = Color(BASICS_TONE), fg = Color.White)
        else BigButton("🔁", tr(lang, "Once more", "एक बार और"), onAgain, bg = if (ok) quiet else Color(BASICS_TONE), fg = if (ok) ink else Color.White)
        Spacer(Modifier.height(10.dp))
        BigButton("🏠", tr(lang, "Home", "होम"), onHome, bg = quiet, fg = ink)
    }
}
