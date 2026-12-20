package ai.anulm.mobile

import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Assignment
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/**
 * The bottom tabs (UI point 8): पढ़ो (home), जाँचो (this file's CheckScreen), बोलो (EnglishScreen), मेरा (MeScreen).
 * Four tabs, not more: a child of 10 finds each in one look, with an icon and a word under it.
 */
@Composable
fun KidTabBar(top: Route, lang: String, onTab: (Route) -> Unit) {
    NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
        for ((r, icon, label) in kidTabs(lang)) NavigationBarItem(selected = top == r, onClick = { onTab(r) },
            icon = { Icon(icon, null) }, label = { Text(label, style = MaterialTheme.typography.labelLarge, maxLines = 1) })
    }
}

/** The same four tabs down the left side on a wide screen (a tablet on its side): a bar along the bottom of a
 *  1280 dp screen spreads them too far apart for one look. */
@Composable
fun KidTabRail(top: Route, lang: String, onTab: (Route) -> Unit) {
    androidx.compose.material3.NavigationRail(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
        androidx.compose.foundation.layout.Spacer(Modifier.weight(1f))
        for ((r, icon, label) in kidTabs(lang)) androidx.compose.material3.NavigationRailItem(selected = top == r, onClick = { onTab(r) },
            icon = { Icon(icon, null) }, label = { Text(label, style = MaterialTheme.typography.labelLarge, maxLines = 1) },
            modifier = Modifier.padding(vertical = 6.dp))
        androidx.compose.foundation.layout.Spacer(Modifier.weight(1f))
    }
}

private fun kidTabs(lang: String) = listOf(
    Triple(Route.Home, Icons.Rounded.MenuBook, tr(lang, "Learn", "पढ़ो")),
    Triple(Route.Check, Icons.Rounded.FactCheck, tr(lang, "Check", "जाँचो")),
    Triple(Route.English, Icons.Rounded.RecordVoiceOver, tr(lang, "Speak", "बोलो")),
    Triple(Route.Me, Icons.Rounded.Face, tr(lang, "Me", "मेरा")),
)

/** "जाँचो": the checking tools, the copy check first and biggest (UI point 9). */
@Composable
fun CheckScreen(vm: ChatViewModel, kid: KidViewModel, act: KidActions) {
    val lang = vm.lang
    val subjects = kid.classSubjects.ifEmpty { kid.subjects }
    Column(Modifier.fillMaxSize()) {
        KidTopBar(tr(lang, "Check", "जाँचो"), lang, onBack = null, icon = Icons.Rounded.FactCheck,
            say = tr(lang, "Check. Take a photo of your copy and every line is checked. Or scan a book page, or check an answer sheet.",
                "जाँचो। अपनी कॉपी की फ़ोटो लो, हर लाइन जाँची जाएगी। या किताब का पेज स्कैन करो, या टेस्ट पेपर हल करके जँचवाओ।"))
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 18.dp, end = 18.dp, bottom = 24.dp)) {
            item {
                HeroButton(Icons.Rounded.PhotoCamera, tr(lang, "Check my copy", "कॉपी जाँचो"),
                    tr(lang, "Photo of your written answer: ✓ or ✗ on each line", "लिखे उत्तर की फ़ोटो: हर लाइन पर ✓ या ✗"),   // C76: as on home
                    0xFF2E7D32, Modifier.enter(0)) { act.chatTool("copy") }
                Spacer(Modifier.height(12.dp))
                HubRow(Icons.Rounded.Edit, tr(lang, "Solve in your notebook", "कॉपी में हल करो"),
                    tr(lang, "8 sums at your level, then a photo checks them", "तुम्हारे स्तर के 8 सवाल, फिर फ़ोटो से जाँच"), COPYWORK_TONE, Modifier.enter(1)) { kid.go(Route.CopyWork) }
                Spacer(Modifier.height(10.dp))
                HubRow(Icons.Rounded.Hearing, tr(lang, "Dictation", "इमला लिखो"),
                    tr(lang, "Anu says a word, you write it", "अनु शब्द बोलेगी, तुम लिखना"), DICTATION_TONE, Modifier.enter(1)) { kid.go(Route.Dictation()) }
                Spacer(Modifier.height(10.dp))
                HubRow(Icons.Rounded.DocumentScanner, tr(lang, "Scan a book page", "किताब का पेज स्कैन करो"),
                    tr(lang, "Read it aloud, ask about it", "सुनो और उस पर सवाल पूछो"), 0xFF00838F, Modifier.enter(1)) { act.chatTool("scan") }
            }
            if (subjects.isEmpty()) item {
                Text(tr(lang, "Test papers come with your class's subjects. They are still opening, or not ready for your class yet.",
                    "टेस्ट पेपर तुम्हारी कक्षा के विषयों के साथ आते हैं। वे अभी खुल रहे हैं, या तुम्हारी कक्षा के लिए अभी तैयार नहीं हैं।"),
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 16.dp))
            }
            if (subjects.isNotEmpty()) {
                item { SectionTitle(tr(lang, "Test papers: solve, then get them checked", "टेस्ट पेपर: हल करो, फिर जँचवाओ")) }
                items(subjects, key = { it.packId }) { s ->
                    HubRow(Icons.AutoMirrored.Rounded.Assignment, s.title(lang), tr(lang, "${s.chapters.size} chapters · questions with marks, like the exam", "${s.chapters.size} अध्याय · परीक्षा जैसे सवाल और अंक"),
                        s.style.color, Modifier.padding(bottom = 10.dp)) { act.sheet(s.packId) }
                }
            }
        }
    }
}

/** "मेरा": the child's own things, which were scattered over the home screen and the settings. */
@Composable
fun MeScreen(vm: ChatViewModel, kid: KidViewModel) {
    val lang = vm.lang
    val p = kid.profile
    Column(Modifier.fillMaxSize()) {
        KidTopBar(tr(lang, "Me", "मेरा"), lang, onBack = null, icon = Icons.Rounded.Face,
            say = tr(lang, "Me. My progress, my tasks, what Anu remembers, settings, and a page for grown-ups.", "मेरा। मेरी प्रगति, मेरे काम, अनु को क्या याद है, सेटिंग, और बड़ों का पेज।"))
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 18.dp, end = 18.dp, bottom = 24.dp)) {
            item {
                Row(Modifier.fillMaxWidth().padding(vertical = 8.dp).enter(0), verticalAlignment = Alignment.CenterVertically) {
                    AvatarBubble(p.avatar, 64.dp, lang = lang)
                    Spacer(Modifier.width(14.dp))
                    Column {
                        val n = p.name.ifBlank { tr(lang, "Friend", "दोस्त") }
                        Text(n, style = MaterialTheme.typography.headlineSmall.fit(n), fontWeight = FontWeight.Bold)
                        Text(tr(lang, "Class ${p.classNo}", "कक्षा ${p.classNo}"), style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Spacer(Modifier.height(8.dp))
                HubRow(Icons.Rounded.Insights, tr(lang, "My progress", "मेरी प्रगति"), tr(lang, "Stars, days, chapters done", "सितारे, दिन, पूरे अध्याय"),
                    0xFF5E35B1, Modifier.enter(1)) { kid.go(Route.Progress()) }
                Spacer(Modifier.height(10.dp))
                HubRow(Icons.Rounded.Checklist, tr(lang, "My tasks", "मेरे काम"), tr(lang, "Homework and reminders", "गृहकार्य और याद दिलाना"),
                    0xFF00A884, Modifier.enter(2)) { kid.go(Route.Todo) }
                Spacer(Modifier.height(10.dp))
                // the child's goals and diary (Goals.kt, Diary.kt), next to the tasks
                HubRow(Icons.Rounded.Flag, tr(lang, "My goals", "मेरे लक्ष्य"),
                    if (kid.dailyGoal > 0) tr(lang, "${kid.todayMinutes()} of ${kid.dailyGoal} minutes today", "आज ${kid.dailyGoal} में से ${kid.todayMinutes()} मिनट")
                    else tr(lang, "How long each day, and goals of your own", "रोज़ कितनी देर, और अपने लक्ष्य"),
                    GOAL_TONE, Modifier.enter(3)) { kid.go(Route.MyGoals) }
                Spacer(Modifier.height(10.dp))
                HubRow(Icons.Rounded.AutoStories, tr(lang, "My diary", "मेरी डायरी"), tr(lang, "A page a day: what I learned, how it felt", "रोज़ एक पन्ना: क्या सीखा, कैसा लगा"),
                    DIARY_TONE, Modifier.enter(3)) { kid.go(Route.MyDiary) }
                Spacer(Modifier.height(10.dp))
                HubRow(Icons.Rounded.Psychology, tr(lang, "What Anu remembers", "अनु को क्या याद है"), tr(lang, "See it, delete it", "देखो, मिटाओ"),
                    0xFFEF6C00, Modifier.enter(3)) { kid.go(Route.Memory) }
                Spacer(Modifier.height(10.dp))
                HubRow(Icons.Rounded.Settings, tr(lang, "Settings", "सेटिंग्स"), tr(lang, "Name, class, language, voice", "नाम, कक्षा, भाषा, आवाज़"),
                    0xFF546E7A, Modifier.enter(4)) { kid.go(Route.Settings) }
                // A27: the grown-ups' page from here too, not only from the bottom of Settings (it asks its own question first)
                Spacer(Modifier.height(10.dp))
                HubRow(Icons.Rounded.FamilyRestroom, tr(lang, "For grown-ups", "बड़ों के लिए"), tr(lang, "Progress report and the plan, for parents", "माता-पिता के लिए रिपोर्ट और प्लान"),
                    0xFF00838F, Modifier.enter(5)) { kid.go(Route.Parents) }
            }
        }
    }
}

/** A big full-width button for the one main job of a screen: icon in a circle, a big word, a line under it. */
@Composable
fun HeroButton(icon: ImageVector, title: String, sub: String, color: Long, modifier: Modifier = Modifier, onClick: () -> Unit) {
    TapCard(onClick, modifier.depth(Corner.XL, Color(color)).fillMaxWidth(), color = Color(color), shape = Corner.XL, label = "$title. $sub") {
        Row(Modifier.heightIn(min = 112.dp).padding(horizontal = 20.dp, vertical = 18.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.floating(2800, 3.dp, 3f).size(68.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.22f)), contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = Color.White, modifier = Modifier.size(38.dp))
            }
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.headlineSmall.fit(title), fontWeight = FontWeight.Bold, color = Color.White)
                Spacer(Modifier.height(4.dp))
                Text(sub, style = MaterialTheme.typography.bodyMedium.fit(sub), color = Color.White.copy(alpha = 0.92f))
            }
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = Color.White, modifier = Modifier.size(30.dp))
        }
    }
}

@Composable
private fun HubRow(icon: ImageVector, title: String, sub: String, color: Long, modifier: Modifier = Modifier, onClick: () -> Unit) {
    TapCard(onClick, modifier.fillMaxWidth(), color = soft(color), shape = ListCardShape, label = title) {
        Row(Modifier.heightIn(min = 72.dp).padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(46.dp).clip(Corner.M).background(Color(color)), contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = Color.White, modifier = Modifier.size(26.dp))
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium.fit(title), fontWeight = FontWeight.Bold, color = onSoft(color))
                Text(sub, style = MaterialTheme.typography.bodySmall.fit(sub), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = onSoft(color))
        }
    }
}
