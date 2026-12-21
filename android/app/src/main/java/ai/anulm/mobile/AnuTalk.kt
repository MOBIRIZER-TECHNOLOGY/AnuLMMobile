package ai.anulm.mobile

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import java.time.LocalDate

/**
 * अनु who talks (Pawan, 19 Dec: "कोई टॉकिंग एवटार … साइड में कुछ बोले, कुछ इफेक्ट्स दिखे"; docs/review/AI_FIRST_PLAN.md).
 * The mascot of Anu.kt with a mouth that moves with the voice: the phone's voice reports each word as it says it
 * (Speaker.word), and every word opens the mouth by how open its vowel is, then lets it close. Engines that report no
 * words get a steady talking movement instead. With अनु's own voice the mouth follows the sound itself
 * (Speaker.loudness), and while that voice is still being made अनु thinks instead of moving a silent mouth. A soft glow pulses behind अनु while it speaks (saffron) or listens
 * (green). Everything is drawn in code: no library, no video, a few shapes a frame; in Lite or with "Remove
 * animations" the glow and the body stand still and the mouth simply shows open while speaking.
 */
object AnuLines {
    /** How far a spoken word opens the mouth, 0.3..1: wide for आ/a/o, narrower for ई/e/i, small and round for ऊ/u. */
    fun mouthFor(word: String): Float {
        val w = word.lowercase()
        if (w.isBlank()) return 0.3f
        val wide = w.count { it in "आाऔौअaoऑॉ" }
        val mid = w.count { it in "एेऐैeओो" }
        val narrow = w.count { it in "इिईीउुऊूiuyऋृ" }
        return when {
            wide > 0 -> 1f
            mid > 0 -> 0.75f
            narrow > 0 -> 0.5f
            else -> 0.6f   // a Hindi consonant alone carries the inherent अ: half open
        }.coerceIn(0.3f, 1f)
    }

    /** The loudness of [pcm] in steps of [window] samples, 0 (silence) to 1 (its loud parts), for the mouth. The loud parts
     *  set the scale, so a soft voice opens the mouth as far as a strong one. */
    fun loudness(pcm: FloatArray, window: Int): FloatArray {
        if (pcm.isEmpty() || window <= 0) return FloatArray(0)
        val rms = FloatArray((pcm.size + window - 1) / window) { i ->
            val from = i * window; val to = minOf(from + window, pcm.size)
            var s = 0f; for (k in from until to) s += pcm[k] * pcm[k]
            kotlin.math.sqrt(s / (to - from))
        }
        val loud = rms.sorted()[(rms.size - 1) * 9 / 10]
        if (loud < 1e-4f) return FloatArray(rms.size)
        return FloatArray(rms.size) { i -> (rms[i] / loud).coerceIn(0f, 1f).let { if (it < 0.08f) 0f else it } }
    }

    /**
     * What अनु says on home: hello for the time of day, then what she remembers from this phone (the chapter last
     * studied and how long ago, reviews due today), then today's lesson. Rules over the child's own history, kept on
     * the phone; said by अनु, but nothing here is made up by a model.
     *
     * [daysAgo]: days since the last study day (null: never studied). [lastTitle]: the chapter last studied or opened.
     * [doneToday]: a step of it was finished (or its practice marked) today. [due]: chapters due for review today.
     * [today]: the title of today's first lesson step, [todayReview] if it is a review.
     */
    fun greeting(name: String, hour: Int, lang: String, lastTitle: String?, daysAgo: Int?, due: Int, today: String?, todayReview: Boolean,
                 doneToday: Boolean): String {
        val hi = lang == "hi"
        val who = name.trim().ifBlank { if (hi) "दोस्त" else "friend" }
        val hello = when (hour) {
            in 4..11 -> if (hi) "सुप्रभात $who!" else "Good morning, $who!"
            in 12..16 -> if (hi) "नमस्ते $who!" else "Hello, $who!"
            in 17..21 -> if (hi) "शुभ संध्या $who!" else "Good evening, $who!"
            else -> if (hi) "अरे $who, इतनी रात को? थोड़ा पढ़ेंगे, फिर सो जाना।" else "Hi $who, up late? A little study, then sleep."
        }
        // C8: a study day with no chapter to name (practice from a scan, words) is still remembered, not "I'm Anu"
        val memory = when {
            daysAgo == null -> if (hi) "मैं अनु हूँ, तुम्हारी पढ़ाई की दोस्त।" else "I'm Anu, your study friend."
            daysAgo <= 0 -> when {
                // C9: praise only for a finished step; a lesson merely opened is "started". The verb goes with "पाठ", so it is right
                // for a feminine title too ("चुंबकों की खोज पढ़ा" was wrong; OPPO, 21 Dec)
                lastTitle != null && doneToday -> if (hi) "आज तुमने $lastTitle का पाठ पढ़ा, बढ़िया!" else "You studied $lastTitle today. Nice!"
                lastTitle != null -> if (hi) "आज तुमने $lastTitle का पाठ शुरू किया।" else "You started $lastTitle today."
                else -> if (hi) "आज फिर मिले!" else "Good to see you again today!"
            }
            daysAgo == 1 -> if (lastTitle == null) (if (hi) "कल तुमने पढ़ाई की थी।" else "You studied yesterday.")
                            else if (hi) "कल तुमने $lastTitle का पाठ पढ़ा था।" else "Yesterday you studied $lastTitle."
            daysAgo < 7 -> if (lastTitle == null) (if (hi) "$daysAgo दिन पहले तुमने पढ़ाई की थी।" else "You studied $daysAgo days ago.")
                           else if (hi) "$daysAgo दिन पहले तुमने $lastTitle का पाठ पढ़ा था।" else "You studied $lastTitle $daysAgo days ago."
            lastTitle == null -> if (hi) "बहुत दिन बाद मिले! चलो फिर से शुरू करें।" else "Long time! Let's start again."
            else -> if (hi) "बहुत दिन बाद मिले! मुझे याद है, हम $lastTitle पढ़ रहे थे।"   /* C57: "हम" is the same for a boy and a girl */ else "Long time! I remember you were on $lastTitle."
        }
        val review = when {
            due <= 0 -> ""
            due == 1 -> if (hi) " एक पुराना पाठ आज दोहराना है, ताकि भूलो नहीं।" else " One old lesson to go over today, so it sticks."
            else -> if (hi) " $due पुराने पाठ आज दोहराने हैं, ताकि भूलो नहीं।" else " $due old lessons to go over today, so they stick."
        }
        val next = when {
            today == null -> if (hi) " आज क्या पढ़ें? कोई किताब का पन्ना दिखाओ या कुछ भी पूछो।" else " What shall we study? Show me a book page or ask anything."
            todayReview -> if (hi) " चलो, पहले $today दोहराते हैं!" else " Let's go over $today first!"
            today == lastTitle -> if (hi) " चलो, इसी में आगे बढ़ते हैं!" else " Let's carry on with it!"
            // C73: one "आज", and a lesson to start, not a chat
            else -> if (hi) " आज का पाठ: $today। चलो शुरू करें!" else " Today's lesson: $today. Let's start!"
        }
        return "$hello $memory$review$next"
    }

    /** Days from the last study day in [days] up to [today]; null if there is none. */
    fun daysSince(days: Set<LocalDate>, today: LocalDate = LocalDate.now()): Int? =
        days.filter { !it.isAfter(today) }.maxOrNull()?.let { (today.toEpochDay() - it.toEpochDay()).toInt() }
}

/** Utterance id for what अनु says on its own (the home greeting), apart from answers and the screen's "फिर सुनाओ". */
const val ANU_SPEECH = -23L

/**
 * अनु with the talking mouth and the glow. [saying]: [sp] is saying what belongs to this अनु (its sound may still be
 * in the making: अनु thinks until it starts); [listening]: the microphone is open.
 */
@Composable
fun AnuTalking(saying: Boolean, sp: Speaker?, modifier: Modifier = Modifier, mood: AnuMood = AnuMood.HELLO,
               listening: Boolean = false, lang: String = "hi") {
    val still = reduceMotion()
    val speaking = saying && sp?.sounding == true
    val word = if (speaking) sp?.word else null
    val loop = rememberInfiniteTransition(label = "anu-talk")
    val t by loop.animateFloat(0f, 1f, infiniteRepeatable(tween(2400, easing = LinearEasing), RepeatMode.Restart), label = "t")
    val pulse by loop.animateFloat(0f, 1f, infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "pulse")
    val open = remember { Animatable(0f) }
    var recent by remember { mutableStateOf(false) }
    LaunchedEffect(word?.n) {
        val w = word ?: return@LaunchedEffect
        recent = true
        open.animateTo(AnuLines.mouthFor(w.word), tween(70))
        open.animateTo(0.15f, tween(170))
        delay(350); recent = false
    }
    // the sound's own loudness, else the opening while a word is said; between words, or with a voice that reports none, the file's own talking loop
    val mouth: () -> Float? = { when { !speaking -> null; still -> 0.6f; else -> sp?.loudness() ?: if (recent) open.value else null } }
    val glow = when { speaking -> Brand.Saffron; listening -> Brand.Leaf; else -> null }
    val desc = when {
        speaking -> tr(lang, "Anu is speaking", "अनु बोल रही है")
        listening -> tr(lang, "Anu is listening", "अनु सुन रही है")
        saying -> tr(lang, "Anu is thinking", "अनु सोच रही है")
        else -> tr(lang, "Anu", "अनु")
    }
    Box(modifier.semantics { contentDescription = desc }, contentAlignment = Alignment.Center) {
        if (glow != null) Canvas(Modifier.fillMaxSize()) {
            val k = if (still) 0.5f else pulse
            val r = size.minDimension / 2
            drawCircle(Brush.radialGradient(listOf(glow.copy(alpha = 0.45f + 0.25f * k), glow.copy(alpha = 0f)), center, r), r * (0.9f + 0.1f * k))
            // sound rings while speaking, one after another
            if (speaking && !still) for (i in 0..1) {
                val ph = ((t * 3f) + i * 0.5f) % 1f
                drawCircle(glow.copy(alpha = 0.35f * (1f - ph)), r * (0.62f + 0.38f * ph), center,
                    style = androidx.compose.ui.graphics.drawscope.Stroke(r * 0.03f))
            }
        }
        Anu(when { speaking -> AnuMood.SPEAK; listening -> AnuMood.LISTEN; saying -> AnuMood.THINK; else -> mood }, Modifier.fillMaxSize().padding(6.dp)
            .clearAndSetSemantics {}, lang, mouth)
    }
}

/**
 * Home's अनु card: अनु beside a speech bubble with [say], the word being spoken lit up karaoke-style. Tap to hear it
 * (or stop). [auto]: say it once by itself when the card first shows (home does this once a day).
 */
@Composable
fun AnuCard(say: String, lang: String, modifier: Modifier = Modifier, auto: Boolean = false, onAutoSaid: () -> Unit = {}) {
    val sp = LocalReplay.current
    val speaking = sp?.speaking == ANU_SPEECH
    LaunchedEffect(auto, say) {
        if (auto && sp != null && say.isNotBlank()) { delay(900); if (sp.speak(ANU_SPEECH, say, lang)) onAutoSaid() }
    }
    val c = MaterialTheme.colorScheme
    TapCard({ if (sp == null) return@TapCard; if (speaking) sp.stop() else sp.speak(ANU_SPEECH, say, lang) }, modifier.fillMaxWidth(),
        color = c.surfaceContainerHigh, shape = Corner.XL,
        label = if (speaking) tr(lang, "Stop Anu", "अनु को रोको") else tr(lang, "Hear Anu: $say", "अनु को सुनो: $say")) {
        Row(Modifier.padding(start = 6.dp, end = 14.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            AnuTalking(speaking, sp, Modifier.size(92.dp).clearAndSetSemantics {}, lang = lang)
            Spacer(Modifier.width(6.dp))
            Column(Modifier.weight(1f)) {
                Text(tr(lang, "Anu", "अनु"), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = c.primary)
                Text(lit(say, if (speaking) sp?.word else null), style = MaterialTheme.typography.bodyMedium.fit(say), color = c.onSurface)
            }
        }
    }
}

/** [text] with the spoken word lit (Karaoke.find from just after the last one found, so repeated words go in order). */
@Composable
internal fun lit(text: String, w: Speaker.Spoken?): AnnotatedString {
    var from by remember(text) { mutableIntStateOf(0) }
    var at by remember(text) { mutableStateOf<IntRange?>(null) }
    LaunchedEffect(text, w?.n) {
        if (w == null) { from = 0; at = null } else Karaoke.find(text, w.word, from)?.let { at = it; from = it.last + 1 }
    }
    val r = at?.takeIf { w != null && it.last < text.length } ?: return AnnotatedString(text)
    return AnnotatedString.Builder(text).apply {
        addStyle(SpanStyle(background = MaterialTheme.colorScheme.tertiaryContainer, color = MaterialTheme.colorScheme.onTertiaryContainer,
            fontWeight = FontWeight.SemiBold), r.first, r.last + 1)
    }.toAnnotatedString()
}

/**
 * अनु at the side of every other screen: slides in while the app reads something aloud (a lesson, an answer, "फिर
 * सुनाओ") with its mouth moving to the words, and goes away when the voice stops, so it never covers a button for
 * long. Tap it to stop the voice. [hidden]: screens that show अनु themselves (home's card).
 */
@Composable
fun AnuDock(sp: Speaker, listening: Boolean, lang: String, hidden: Boolean, modifier: Modifier = Modifier) {
    val speaking = sp.speaking != null && sp.speaking != ANU_SPEECH
    val show = !hidden && (speaking || listening)
    AnimatedVisibility(show, modifier, enter = scaleIn(tween(220), 0.4f) + fadeIn(tween(220)), exit = scaleOut(tween(200), 0.4f) + fadeOut(tween(200))) {
        TapCard({ sp.stop() }, Modifier.size(84.dp), color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.92f),
            shape = androidx.compose.foundation.shape.CircleShape, label = tr(lang, "Anu is reading. Tap to stop", "अनु पढ़ रही है। रोकने के लिए छुओ")) {
            AnuTalking(speaking, sp, Modifier.fillMaxSize().clearAndSetSemantics {}, listening = listening, lang = lang)
        }
    }
}
