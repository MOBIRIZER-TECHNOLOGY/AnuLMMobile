package ai.anulm.mobile

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Phones and tablets (Pawan, 19 Dec: "Android phones and Android tablets first"). Three widths, as Material counts them:
 * a phone (under 600 dp), an 8" or 10" tablet held upright (600-840 dp: 686 dp and 800 dp on the two test tablets),
 * and a tablet on its side or a phone turned sideways (840 dp and up).
 */
enum class WidthClass { COMPACT, MEDIUM, EXPANDED;
    companion object {
        fun of(width: Dp): WidthClass = when { width < 600.dp -> COMPACT; width < 840.dp -> MEDIUM; else -> EXPANDED }
    }
}

/** The window's width class, set once by [KidShell]. */
val LocalWidthClass = staticCompositionLocalOf { WidthClass.COMPACT }

/** How wide a screen's content may grow on a big screen, centred: lines of reading stay short enough to follow, and
 *  the hubs (home, a subject, a chapter) keep their cards from stretching across a 10" tablet on its side. */
object ContentWidth {
    // C39: 640 dp keeps a line of a lesson or a question to about 70 characters on an 800 dp tablet
    val READ = 640.dp
    val HUB = 960.dp

    /** Reading screens (a lesson, practice, a chat, a quiz, the settings and lists); everything else is a hub. */
    fun of(r: Route): Dp = when (r) {
        is Route.Learn, is Route.Practice, is Route.SheetCheck, Route.Chat, Route.Reading, is Route.Words, Route.LevelCheck, is Route.Basics, is Route.Games, is Route.ReadBasics, Route.CopyWork, is Route.Dictation,
        Route.Settings, Route.Parents, Route.Memory, Route.Todo, Route.MyGoals, Route.MyDiary, Route.Onboarding, is Route.Book -> READ
        else -> HUB
    }
}

/** A grid's columns at a width: the phone's count up to 560 dp, half as many again up to 840 dp, then twice as many
 *  (four classes a row on a phone, six on an 8" tablet, eight on a 10" tablet on its side). */
fun gridColumns(phone: Int, width: Dp): Int = when {
    width < 560.dp -> phone
    width < 840.dp -> (phone * 3 + 1) / 2
    else -> phone * 2
}
