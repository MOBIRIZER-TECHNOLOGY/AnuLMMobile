package ai.anulm.mobile

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp

/**
 * Each class's own look on the class tiles (onboarding, Settings, the class sheet): a colour, a picture and a few
 * words it "says" (Pawan, 19 Dec: "हर कक्षा कुछ कहता है"; the old tiles were five repeating colours with "कक्षा").
 * The pictures are the phone's emoji, so nothing is drawn or licensed from elsewhere. The words are one short word
 * each: a 4-column tile on a 720 px phone fits about nine letters. The pictures grow up with the child (plan doc of
 * 19 Dec: "Class 1 बस्ता लिए बच्चा, Class 5 साइकिल, Class 10 बड़ा विद्यार्थी"): the school bag, crayons, a kite, … a
 * bicycle, … the older student, the graduate's cap.
 */
object ClassArt {
    data class Look(val emoji: String, val color: Long, val en: String, val hi: String) {
        /** Top left lighter, bottom right the colour itself: the same light as the subject cards. */
        val brush: Brush get() = Brush.linearGradient(listOf(lerp(Color(color), Color.White, 0.22f), Color(color)))
    }

    private val LOOKS = mapOf(
        1 to Look("🎒", 0xFFE8533A, "Start", "शुरुआत"),
        2 to Look("🖍️", 0xFF7E57C2, "Play", "खेल-खेल"),
        3 to Look("🪁", 0xFF00897B, "Fly high", "ऊँची उड़ान"),
        4 to Look("🌻", 0xFFD9730D, "Bloom", "खिलो"),
        5 to Look("🚲", 0xFF1E88E5, "Explore", "खोजी"),
        6 to Look("🧭", 0xFFE64A19, "New paths", "नई राह"),
        7 to Look("🔬", 0xFF2E7D32, "Try it", "प्रयोग"),
        8 to Look("🧩", 0xFFC2185B, "Puzzle", "पहेली"),
        9 to Look("🚀", 0xFF3949AB, "Lift-off", "उड़ान"),
        10 to Look("🧑‍🎓", 0xFFB26A00, "Boards", "बोर्ड"),
        11 to Look("🧬", 0xFF00838F, "Go deep", "गहराई"),
        12 to Look("🎓", 0xFF6A1B9A, "Finish", "मंज़िल"),
    )

    fun of(classNo: Int): Look = LOOKS[classNo] ?: LOOKS.getValue(6)
}
