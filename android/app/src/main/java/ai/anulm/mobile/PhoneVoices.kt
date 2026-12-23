package ai.anulm.mobile

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/** The phone's own voices, to hear and pick one for Hindi and one for English (Pawan, 23 Dec 2026: the OPPO keeps 4 Hindi
 *  and 6 UK English Google voices and he wants to choose by ear). Only voices that need no network are offered (Speaker);
 *  English offers the UK ones when the phone has any, as the app writes and speaks UK English. Nothing picked: the app
 *  picks as before (Speaker.voiceFor). */
object PhoneVoices {
    /** A voice of the phone's engine: its name and the language and country of its locale. */
    data class V(val name: String, val language: String, val country: String)

    private val NAME = Regex("""[A-Za-z0-9_-]{1,64}""")
    /** A stored voice name, or "" when it is not one (the prefs are the phone's, but a name goes to the engine as is). */
    fun clean(s: String?): String = s?.takeIf { NAME.matches(it) }.orEmpty()

    /** The picks of [p] for Speaker.picked. */
    fun picked(p: Profile): Map<String, String> = buildMap {
        if (p.phoneVoiceHi.isNotEmpty()) put("hi", p.phoneVoiceHi)
        if (p.phoneVoiceEn.isNotEmpty()) put("en", p.phoneVoiceEn)
    }

    /** The voices to offer for [lang], in a steady order: English the UK ones when there are any; "…-language" (the
     *  engine's other name for its default voice of a locale) left out while real voices are there. */
    fun choices(lang: String, voices: List<V>): List<String> {
        val own = voices.filter { it.language == lang }
        val uk = if (lang == "en") own.filter { it.country == "GB" }.ifEmpty { own } else own
        val real = uk.filterNot { it.name.endsWith("-language") }.ifEmpty { uk }
        return real.map { it.name }.distinct().sorted()
    }

    /** A short name to show: "hi-in-x-hia-local" → "hia"; any other name as it is. */
    fun short(name: String): String = Regex("""^[a-z]{2}-[a-z]{2}-x-([a-z0-9]+)-(?:local|network)$""").find(name)?.groupValues?.get(1) ?: name

    fun sample(lang: String) = if (lang == "hi") "नमस्ते! मैं अनु हूँ। आज हम पौधों और रंगों के बारे में पढ़ेंगे।"
        else "Hello! I am Anu. Today we will read about plants and their favourite colours."
}

/** The settings' list of the phone's voices for each language: tap a row to pick it (and hear it), ▶ to only hear it. */
@Composable
fun PhoneVoicePicker(vm: ChatViewModel, kid: KidViewModel, lang: String, save: (Profile) -> Unit) {
    var all by remember { mutableStateOf<List<PhoneVoices.V>>(emptyList()) }
    // the engine lists its voices once it is up, a moment after the app starts
    LaunchedEffect(Unit) {
        repeat(20) {
            all = listOf("hi", "en").flatMap { l -> vm.speaker.offlineVoices(l).map { PhoneVoices.V(it.name, it.locale.language, it.locale.country) } }
            if (all.isNotEmpty()) return@LaunchedEffect
            delay(500)
        }
    }
    val p = kid.profile
    for (l in listOf("hi", "en")) {
        val names = PhoneVoices.choices(l, all)
        val chosen = if (l == "hi") p.phoneVoiceHi else p.phoneVoiceEn
        val label = if (l == "hi") tr(lang, "Phone's voice for Hindi", "हिंदी के लिए फ़ोन की आवाज़") else tr(lang, "Phone's voice for English", "English के लिए फ़ोन की आवाज़")
        Text(label, style = MaterialTheme.typography.titleSmall.fit(label), fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 16.dp, bottom = 4.dp))
        if (names.isEmpty()) {
            val t = tr(lang, "No voice for this language on this phone without the internet (Settings › Text-to-speech).",
                "इस फ़ोन पर इस भाषा की बिना इंटरनेट वाली आवाज़ नहीं है (Settings › Text-to-speech)।")
            Text(t, style = MaterialTheme.typography.bodySmall.fit(t), color = MaterialTheme.colorScheme.onSurfaceVariant)
            continue
        }
        fun pick(name: String) {
            val np = if (l == "hi") kid.profile.copy(phoneVoiceHi = name) else kid.profile.copy(phoneVoiceEn = name)
            save(np)
            vm.speaker.picked = PhoneVoices.picked(np)
        }
        fun hear(name: String?) { vm.speaker.speak(SCREEN_SPEECH, PhoneVoices.sample(l), l, name) }
        // "" first: the app's own pick, as before (and what stays until one is picked)
        val auto = vm.speaker.voiceFor(l)?.takeIf { chosen.isEmpty() }?.name
        VoiceRow(tr(lang, "Let the app pick", "ऐप ख़ुद चुने") + (auto?.let { " (${PhoneVoices.short(it)})" } ?: ""), chosen.isEmpty() || chosen !in names, lang,
            onPick = { pick(""); hear(null) }, onHear = { hear(auto) })
        names.forEachIndexed { i, n ->
            VoiceRow(tr(lang, "Voice ${i + 1}", "आवाज़ ${i + 1}") + " · ${PhoneVoices.short(n)}", n == chosen, lang,
                onPick = { pick(n); hear(n) }, onHear = { hear(n) })
        }
    }
}

@Composable
private fun VoiceRow(text: String, on: Boolean, lang: String, onPick: () -> Unit, onHear: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
        TapCard(onPick, Modifier.weight(1f), color = if (on) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
            shape = Corner.L, label = text, role = Role.RadioButton) {
            Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).semantics { selected = on }
                .then(if (!on) Modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant, Corner.L) else Modifier)
                .padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                RadioButton(selected = on, onClick = null)
                Spacer(Modifier.width(8.dp))
                Text(text, style = MaterialTheme.typography.titleMedium.fit(text), fontWeight = if (on) FontWeight.Bold else FontWeight.Normal)
            }
        }
        Spacer(Modifier.width(8.dp))
        FilledTonalIconButton(onHear, Modifier.size(52.dp)) {
            Icon(Icons.Rounded.PlayArrow, tr(lang, "Hear it", "सुनो"), Modifier.size(30.dp))
        }
    }
}
