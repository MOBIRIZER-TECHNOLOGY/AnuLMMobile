package ai.anulm.mobile

import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/** A subject: a coloured banner with the whole subject's progress, its tools, then every chapter with a ring. */
@Composable
fun SubjectScreen(vm: ChatViewModel, kid: KidViewModel, packId: String, act: KidActions) {
    val lang = vm.lang
    if (!kid.loaded) { LoadingScreen(); return }   // B31: a spinner, not a blank screen;                      // the subjects are still being read (a screen opened at start)
    val s = kid.subject(packId) ?: run { androidx.compose.runtime.LaunchedEffect(Unit) { kid.back() }; return }
    val st = s.style
    val ver by vm.progress.version.collectAsState()
    val rows = remember(ver, packId) { s.chapters.map { it to vm.progress.chapter(packId, it.no) } }
    val whole = KidProgressMath.subject(rows.map { (_, p) -> KidProgressMath.chapter(p.stepsDone, p.stepsTotal, p.bestPracticePct) })

    val ls = kid.listState(Route.Subject(packId))
    Box(Modifier.fillMaxSize()) {
    LazyColumn(Modifier.fillMaxSize(), state = ls, contentPadding = PaddingValues(bottom = 28.dp)) {
        item { Banner(s, lang, whole, onBack = { kid.back() }) }
        item {
            // wraps instead of scrolling: the third chip was cut at the edge and looked broken
            @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
            androidx.compose.foundation.layout.FlowRow(Modifier.padding(horizontal = 18.dp, vertical = 14.dp).enter(1),
                horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                StatChip("💬", tr(lang, "Ask", "पूछो"), soft(st.color), onSoft(st.color)) { act.subjectChat(packId) }
                // short labels so the three fit one row (the long ones pushed "प्रगति" to a row of its own); one name for the
                // board-style sheet everywhere: "टेस्ट पेपर"
                StatChip("📝", tr(lang, "Test paper", "टेस्ट पेपर"), soft(0xFF43A047), onSoft(0xFF43A047)) { act.sheet(packId) }
                // C24: "Stats" in English too, so the three chips share one row in both languages
                StatChip("📊", tr(lang, "Stats", "प्रगति"), soft(0xFF5E35B1), onSoft(0xFF5E35B1)) { kid.go(Route.Progress(packId)) }
            }
        }
        item { SectionTitle(tr(lang, "Chapters", "अध्याय"), Modifier.padding(horizontal = 18.dp)) }
        itemsIndexed(rows, key = { _, r -> r.first.no }) { i, (ch, p) ->
            ChapterRow(s, ch, lang, KidProgressMath.chapter(p.stepsDone, p.stepsTotal, p.bestPracticePct), p.stars,
                Anim.forChapter(packId, ch.no).isNotEmpty(), Modifier.padding(horizontal = 18.dp, vertical = 6.dp).enter(2 + i)) { act.chapter(packId, ch.no) }
        }
        item { Spacer(Modifier.navigationBarsPadding()) }
    }
    // The coloured banner reaches under the status bar; once it moves, a strip keeps the clock readable.
    StatusScrim(ls)
    }
}

@Composable
private fun Banner(s: KidSubject, lang: String, fraction: Float, onBack: () -> Unit) {
    val st = s.style
    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(bottomStart = 32.dp, bottomEnd = 32.dp)).background(subjectBrush(st))) {
        // the subject's picture, big and faint, running off the bottom corner (a detailed emoji there fought the ring)
        SubjectIcon(st.key, Modifier.align(Alignment.BottomEnd).offset(x = 40.dp, y = 44.dp).size(132.dp), Color.White.copy(alpha = 0.12f))
        Column(Modifier.statusBarsPadding().padding(bottom = 22.dp)) {
            Row(Modifier.fillMaxWidth().padding(start = 4.dp, top = 4.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, tr(lang, "Back", "पीछे"), tint = Color.White)
                }
                Spacer(Modifier.weight(1f))
                ReplayButton(s.title(lang) + ". " + s.chapters.joinToString(". ") { tr(lang, "Chapter ${it.no}, ", "अध्याय ${it.no}, ") + it.title(lang) }, lang, tint = Color.White)
            }
            Row(Modifier.padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    val t = s.title(lang)
                    Text(t, style = MaterialTheme.typography.headlineSmall.fit(t), fontWeight = FontWeight.Bold, color = Color.White,
                        modifier = Modifier.semantics { heading() })
                    val sub = tr(lang, "${s.chapters.size} chapters · ${(fraction * 100).toInt()}% done", "${s.chapters.size} अध्याय · ${(fraction * 100).toInt()}% पूरा")
                    Text(sub, style = MaterialTheme.typography.bodyMedium.fit(sub), color = Color.White)
                    Spacer(Modifier.height(6.dp))
                    val cheer = KidProgressMath.cheer(fraction, lang)
                    Text(cheer, style = MaterialTheme.typography.bodyMedium.fit(cheer), color = Color.White, fontWeight = FontWeight.SemiBold)
                }
                ProgressRing(fraction, Color.White, 76.dp, 8.dp, track = Color.White.copy(alpha = 0.3f)) {
                    Text("${(fraction * 100).toInt()}%", color = Color.White, fontWeight = FontWeight.Bold, fontSize = with(androidx.compose.ui.platform.LocalDensity.current) { 18.dp.toSp() })
                }
            }
        }
    }
}

@Composable
fun ChapterRow(s: KidSubject, ch: KidChapter, lang: String, fraction: Float, stars: Int, moving: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val st = s.style
    val title = ch.title(lang)
    TapCard(onClick, modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surfaceContainerLow, shape = ListCardShape,
        label = tr(lang, "Chapter ${ch.no}: $title, ${(fraction * 100).toInt()}% done", "अध्याय ${ch.no}: $title, ${(fraction * 100).toInt()}% पूरा") +
            (if (stars > 0) tr(lang, ", $stars stars", ", $stars सितारे") else "") + (if (moving) tr(lang, ", has moving pictures", ", चलती तस्वीरें हैं") else "")) {
        Row(Modifier.heightIn(min = 76.dp).padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            ProgressRing(fraction, Color(st.color), 54.dp, 6.dp, track = Color(st.color).copy(alpha = if (isDark()) 0.32f else 0.18f)) {
                Text(if (fraction >= 1f) "✓" else "${ch.no}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = onSoft(st.color))
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium.fit(title), fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                val topics = ch.topics(lang).joinToString(" · ")
                if (topics.isNotBlank()) Text(topics, style = MaterialTheme.typography.bodySmall.fit(topics), color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (stars > 0 || moving) Row(Modifier.padding(top = 2.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (stars > 0) Text("⭐ $stars", style = MaterialTheme.typography.labelMedium, color = onSoft(0xFFB37800))
                    if (moving) { val m = tr(lang, "🎬 Moving pictures", "🎬 चलती तस्वीरें"); Text(m, style = MaterialTheme.typography.labelMedium.fit(m), color = onSoft(st.color)) }
                }
            }
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = onSoft(st.color), modifier = Modifier.size(28.dp))
        }
    }
}
