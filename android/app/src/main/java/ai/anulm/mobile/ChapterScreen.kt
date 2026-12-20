package ai.anulm.mobile

import androidx.compose.ui.semantics.clearAndSetSemantics

import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.automirrored.rounded.Assignment
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** A chapter: its topics, the four big ways to study it, "see it move" animations, and how it is going. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChapterScreen(vm: ChatViewModel, kid: KidViewModel, packId: String, no: Int, act: KidActions) {
    val lang = vm.lang
    if (!kid.loaded) { LoadingScreen(); return }   // B37: a spinner, not a blank screen
    val s = kid.subject(packId)
    val ch = s?.chapter(no)
    if (s == null || ch == null) { LaunchedEffect(Unit) { kid.back() }; return }
    val st = s.style
    val ver by vm.progress.version.collectAsState()
    val p = remember(ver, packId, no) { vm.progress.chapter(packId, no) }
    val f = KidProgressMath.chapter(p.stepsDone, p.stepsTotal, p.bestPracticePct)
    val scenes = Anim.forChapter(packId, no)
    val title = ch.title(lang)

    val ls = kid.listState(Route.Chapter(packId, no))
    Box(Modifier.fillMaxSize()) {
    LazyColumn(Modifier.fillMaxSize(), state = ls, contentPadding = PaddingValues(bottom = 28.dp)) {
        item {
            Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(bottomStart = 32.dp, bottomEnd = 32.dp)).background(subjectBrush(st))) {
                // B38: decoration, not read aloud. C25: smaller and set low, so it stays under the top bar's buttons
                Text("${ch.no}", fontSize = 112.sp, fontWeight = FontWeight.Black, color = Color.White.copy(alpha = 0.14f),
                    modifier = Modifier.align(Alignment.BottomEnd).offset(y = 36.dp).padding(end = 12.dp).clearAndSetSemantics {})
                Column(Modifier.statusBarsPadding().padding(bottom = 20.dp)) {
                    Row(Modifier.fillMaxWidth().padding(start = 4.dp, top = 4.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { kid.back() }) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, tr(lang, "Back", "पीछे"), tint = Color.White)
                        }
                        Spacer(Modifier.weight(1f))
                        ReplayButton(tr(lang, "Chapter ${ch.no}. ", "अध्याय ${ch.no}। ") + title + ". " +
                            ch.topics(lang).take(6).joinToString(", "), lang, tint = Color.White)
                        HomeButton(lang, tint = Color.White)
                    }
                    Column(Modifier.padding(horizontal = 20.dp)) {
                        val sub = "${s.name(lang)} · ${tr(lang, "Chapter ${ch.no}", "अध्याय ${ch.no}")}"
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            SubjectIcon(st.key, Modifier.size(20.dp), Color.White.copy(alpha = 0.92f))
                            Spacer(Modifier.width(8.dp))
                            Text(sub, style = MaterialTheme.typography.labelLarge.fit(sub), color = Color.White)
                        }
                        Text(title, style = MaterialTheme.typography.headlineSmall.fit(title), fontWeight = FontWeight.Bold, color = Color.White,
                            modifier = Modifier.semantics { heading() })
                        Spacer(Modifier.height(10.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            for (t in ch.topics(lang)) Text(t, style = MaterialTheme.typography.labelMedium.fit(t), color = Color.White,
                                modifier = Modifier.clip(Corner.Pill).background(Color.Black.copy(alpha = 0.22f)).padding(horizontal = 10.dp, vertical = 4.dp))   // B39: a darker chip, so white text reads
                        }
                    }
                }
            }
        }
        item {
            Column(Modifier.padding(horizontal = 18.dp)) {
                Spacer(Modifier.height(16.dp))
                // Learn first and biggest: it is where a chapter starts.
                TapCard({ act.learn(packId, no) }, Modifier.fillMaxWidth().enter(1), brush = subjectBrush(st), shape = Corner.XL,
                    label = tr(lang, "Learn this chapter", "यह अध्याय सीखो")) {
                    Row(Modifier.heightIn(min = 92.dp).padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(58.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.25f)), contentAlignment = Alignment.Center) { Icon(Icons.AutoMirrored.Rounded.MenuBook, null, tint = Color.White, modifier = Modifier.size(32.dp)) }
                        Spacer(Modifier.width(16.dp))
                        Column(Modifier.weight(1f)) {
                            val t = if (p.stepsDone in 1 until p.stepsTotal) tr(lang, "Keep learning", "आगे सीखो") else tr(lang, "Learn", "सीखो")
                            Text(t, style = MaterialTheme.typography.titleLarge.fit(t), fontWeight = FontWeight.Bold, color = Color.White)
                            val sub = if (p.stepsTotal > 0) tr(lang, "${p.stepsDone} of ${p.stepsTotal} steps · small steps, with stars", "${p.stepsTotal} में से ${p.stepsDone} कदम · छोटे कदम, सितारों के साथ")
                                      else tr(lang, "Small steps, with stars", "छोटे-छोटे कदम, सितारों के साथ")
                            Text(sub, style = MaterialTheme.typography.bodySmall.fit(sub), color = Color.White)
                        }
                        Icon(Icons.Rounded.PlayArrow, null, tint = Color.White, modifier = Modifier.size(34.dp))
                    }
                }
                Spacer(Modifier.height(12.dp))
                val acts = listOf(
                    Act(Icons.Rounded.Edit, tr(lang, "Practice", "अभ्यास"), tr(lang, "Questions with marks", "अंकों वाले सवाल"), 0xFFFF7043) { act.practice(packId, no) },
                    Act(Icons.AutoMirrored.Rounded.Assignment, tr(lang, "Test paper", "टेस्ट पेपर"), tr(lang, "Solve on paper", "कागज़ पर हल करो") /* C26: one line, so the tiles of a row match */, 0xFF43A047) { act.sheet(packId) },
                    Act(Icons.AutoMirrored.Rounded.Chat, tr(lang, "Ask about it", "इस पर पूछो"), tr(lang, "Only this chapter", "सिर्फ़ यह अध्याय"), 0xFF7C4DFF) { act.chapterChat(packId, no) },
                    Act(Icons.Rounded.Insights, tr(lang, "My progress", "मेरी प्रगति"), tr(lang, "Stars and scores", "सितारे और अंक"), 0xFF1E88E5) { kid.go(Route.Progress(packId)) },
                )
                Grid(acts) { a, m ->
                    TapCard(a.onClick, m.heightIn(min = 108.dp).enter(2), color = soft(a.color), shape = Corner.XL, label = "${a.title}. ${a.sub}") {
                        Column(Modifier.padding(14.dp)) {
                            Box(Modifier.size(44.dp).clip(Corner.M).background(Color(a.color)), contentAlignment = Alignment.Center) { Icon(a.icon, null, tint = Color.White, modifier = Modifier.size(24.dp)) }
                            Spacer(Modifier.height(8.dp))
                            Text(a.title, style = MaterialTheme.typography.titleSmall.fit(a.title), fontWeight = FontWeight.Bold, color = onSoft(a.color))
                            Text(a.sub, style = MaterialTheme.typography.bodySmall.fit(a.sub), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
        if (scenes.isNotEmpty()) item {
            Column(Modifier.padding(horizontal = 18.dp).enter(3)) {
                SectionTitle(tr(lang, "See it move", "चलती तस्वीर में देखो"))
                for ((i, sc) in scenes.withIndex()) {
                    val t = sc.title(lang)
                    TapCard({ act.scene(packId, no, i) }, Modifier.fillMaxWidth().padding(bottom = 10.dp), color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = Corner.XL, label = tr(lang, "Play: $t", "चलाओ: $t")) {
                        Row(Modifier.heightIn(min = 68.dp).padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(48.dp).clip(Corner.M).background(soft(st.color)), contentAlignment = Alignment.Center) { Text(sc.emoji, fontSize = Glyph.L) }
                            Spacer(Modifier.width(14.dp))
                            Text(t, style = MaterialTheme.typography.titleMedium.fit(t), fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            Box(Modifier.size(44.dp).clip(CircleShape).background(Color(st.color)), contentAlignment = Alignment.Center) { Icon(Icons.Rounded.PlayArrow, null, tint = Color.White, modifier = Modifier.size(28.dp)) }
                        }
                    }
                }
            }
        }
        item {
            Column(Modifier.padding(horizontal = 18.dp).enter(4)) {
                SectionTitle(tr(lang, "How it is going", "अब तक कैसा रहा"))
                Row(Modifier.fillMaxWidth().clip(Corner.XL).background(MaterialTheme.colorScheme.surfaceContainerLow).padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    ProgressRing(f, Color(st.color), 64.dp, 7.dp) { Text("${(f * 100).toInt()}%", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold) }
                    Spacer(Modifier.width(16.dp))
                    Column(Modifier.weight(1f)) {
                        val a = tr(lang, if (p.stars == 1) "⭐ 1 star" else "⭐ ${p.stars} stars", if (p.stars == 1) "⭐ 1 सितारा" else "⭐ ${p.stars} सितारे")
                        Text(a, style = MaterialTheme.typography.titleMedium.fit(a), fontWeight = FontWeight.Bold)
                        val b = if (p.bestPracticePct >= 0) tr(lang, "Best practice score: ${p.bestPracticePct}%", "सबसे अच्छा अभ्यास: ${p.bestPracticePct}%")
                                else tr(lang, "No practice yet", "अभी अभ्यास नहीं किया")
                        Text(b, style = MaterialTheme.typography.bodyMedium.fit(b), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        val c = KidProgressMath.cheer(f, lang)
                        Text(c, style = MaterialTheme.typography.bodyMedium.fit(c), color = onSoft(st.color), fontWeight = FontWeight.SemiBold)
                    }
                }
                // the skill map for this chapter (Mastery): each topic, how sure the app is the child knows it
                val topics = remember(vm.allPacks, packId, no, lang) {
                    // packs hold each topic in Hindi and in English: the screen's language only, else whatever there is
                    val all = vm.pack(packId)?.chunks?.filter { it.chapterNo == no }?.distinctBy { it.id }.orEmpty()
                    all.filter { it.lang == lang }.ifEmpty { all }.map { it.id to it.topic } }
                if (topics.isNotEmpty()) {
                    val ver by vm.progress.version.collectAsState()
                    val levels = remember(ver, topics) { topics.map { (id, name) -> name to vm.skills.get("$packId:$id").level } }
                    Spacer(Modifier.height(10.dp))
                    SkillList(levels, kid.profile, lang)
                }
                if (p.weakTopics.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    val w = tr(lang, "Look at these again:", "इन्हें फिर से देखो:")
                    Text(w, style = MaterialTheme.typography.labelLarge.fit(w), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    for (t in p.weakTopics.take(3)) Text("• $t", style = MaterialTheme.typography.bodyMedium.fit(t), maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                }
                Spacer(Modifier.navigationBarsPadding())
            }
        }
    }
    // The coloured banner reaches under the status bar; once it moves, a strip keeps the clock readable.
    StatusScrim(ls)
    }
}

private class Act(val icon: androidx.compose.ui.graphics.vector.ImageVector, val title: String, val sub: String, val color: Long, val onClick: () -> Unit)

/** Each topic of the chapter with its mastery: पक्का (three right in a row), सीख रहे, फिर देखो, or नया. */
@Composable
private fun SkillList(levels: List<Pair<String, Mastery.Level>>, me: Profile, lang: String) {
    Column(Modifier.fillMaxWidth().clip(Corner.XL).background(MaterialTheme.colorScheme.surfaceContainerLow).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        val h = tr(lang, "What you can do in this chapter", "इस अध्याय में क्या-क्या आता है")
        Text(h, style = MaterialTheme.typography.titleSmall.fit(h), fontWeight = FontWeight.Bold)
        for ((name, lv) in levels) Row(verticalAlignment = Alignment.CenterVertically) {
            Text(name, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium.fit(name), maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            val (emoji, en, hi, tone) = when (lv) {
                Mastery.Level.STRONG -> Badge4("✅", "Strong", "पक्का", 0xFF2E7D32)
                Mastery.Level.LEARNING -> Badge4("🌱", "Learning", me.g("सीख रहा", "सीख रही"), 0xFF1E88E5)   // C57
                Mastery.Level.WEAK -> Badge4("🔁", "Look again", "फिर देखो", 0xFFE65100)
                Mastery.Level.NEW -> Badge4("✨", "New", "नया", 0xFF757575)
            }
            val t = "$emoji " + tr(lang, en, hi)
            Text(t, Modifier.clip(Corner.Pill).background(soft(tone)).padding(horizontal = 10.dp, vertical = 3.dp),
                style = MaterialTheme.typography.labelMedium.fit(t), color = onSoft(tone), fontWeight = FontWeight.SemiBold)
        }
    }
}

private data class Badge4(val emoji: String, val en: String, val hi: String, val tone: Long)
