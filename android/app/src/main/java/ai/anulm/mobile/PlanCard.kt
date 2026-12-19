package ai.anulm.mobile

import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Icon
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/**
 * The 7-day plan ("मेरा प्लान बनाओ", StudyPlan) as a card in the chat: one block per day, today's coloured and
 * marked, each task with its icon and the chapter's name. The OPPO review found the chat text ("सीखो विज्ञान 2 ·
 * शब्द: परिवार") hard for a child to read; the same text is still what is read aloud.
 */
@Composable
fun PlanCard(plan: List<StudyPlan.Day>, lang: String, modifier: Modifier = Modifier, onTask: ((StudyPlan.Task) -> Unit)? = null) {
    val hi = lang == "hi"
    val wd = if (hi) listOf("सोम", "मंगल", "बुध", "गुरु", "शुक्र", "शनि", "रवि") else listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
    Column(modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(MaterialTheme.colorScheme.surfaceContainerLow).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        val head = tr(lang, "🗓️ Your plan for 7 days", "🗓️ तुम्हारा 7 दिन का प्लान")
        Text(head, style = MaterialTheme.typography.titleMedium.fit(head), fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 4.dp))
        plan.forEachIndexed { i, d ->
            val today = i == 0
            val name = wd[d.date.dayOfWeek.value - 1]
            val label = when (i) { 0 -> tr(lang, "Today · $name", "आज · $name"); 1 -> tr(lang, "Tomorrow · $name", "कल · $name"); else -> name }
            val bg = if (today) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface
            val fg = if (today) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(bg).padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(label, style = MaterialTheme.typography.labelLarge.fit(label), fontWeight = FontWeight.Bold, color = fg.copy(alpha = if (today) 1f else 0.75f))
                for (t in d.tasks) TaskLine(t, lang, fg, onTask)
            }
        }
        val foot = tr(lang, "Today's part is on the home screen under \"Today's lesson\". To change it, say \"make my plan\" again.",
            "आज वाला हिस्सा होम पर \"आज का पाठ\" में है। बदलना हो तो फिर से \"मेरा प्लान बनाओ\" बोलो।")
        Text(foot, style = MaterialTheme.typography.bodySmall.fit(foot), color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 4.dp))
    }
}

@Composable
private fun TaskLine(t: StudyPlan.Task, lang: String, fg: Color, onTask: ((StudyPlan.Task) -> Unit)?) {
    val (icon, verb) = when (t.kind) {
        StudyPlan.Kind.LEARN -> "📖" to tr(lang, "Learn", "सीखो")
        StudyPlan.Kind.PRACTICE -> "✏️" to tr(lang, "Practise", "अभ्यास")
        StudyPlan.Kind.WORDS -> "🔤" to tr(lang, "Words", "शब्द")
        StudyPlan.Kind.FOUNDATION -> "🧱" to tr(lang, "Basics", "बुनियाद")
    }
    val what = t.ch?.let { "${it.subject}: ${it.title}" } ?: t.words.orEmpty()
    val line = "$verb · $what"
    // B153: a learn or practice task opens its chapter
    val open = onTask != null && t.ch != null && (t.kind == StudyPlan.Kind.LEARN || t.kind == StudyPlan.Kind.PRACTICE)
    Row(Modifier.fillMaxWidth().then(if (open) Modifier.clip(RoundedCornerShape(10.dp)).heightIn(min = 48.dp)
            .clickable(role = Role.Button, onClickLabel = tr(lang, "Start", "शुरू करो")) { onTask!!(t) } else Modifier),
        verticalAlignment = Alignment.CenterVertically) {
        Text(icon, Modifier.width(26.dp))
        Text(line, style = MaterialTheme.typography.bodyMedium.fit(line), color = fg, maxLines = 2, overflow = TextOverflow.Ellipsis,   // long Hindi chapter names were cut
            modifier = Modifier.weight(1f))
        if (open) Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = fg.copy(alpha = 0.7f))
    }
}
