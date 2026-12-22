package ai.anulm.mobile

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** A practice set is made on the screen's thread: class 10 maths chapter 14 (प्रायिकता) took long enough on the OPPO for
 *  Android to close the app (night check 23 Dec 2026). Every chapter's set is made in well under 0.1 s here (it was up to 0.13 s; the phone is many times slower). */
class PracticeSpeedTest {
    @Test fun everyChaptersSetIsQuick() {
        for (f in File("src/main/assets/packs").listFiles { f -> f.name.endsWith(".pack") }!!) {
            val p = f.inputStream().use { StudyPack.read(it) }
            for (ch in ChapterInfo.of(p)) {
                val l = Learn.langFor(p, ch.no, "hi")
                val t0 = System.nanoTime(); Practice.fromChapter(p, ch.no, l); val ms = (System.nanoTime() - t0) / 1_000_000
                println("${p.id} ${ch.no}: $ms ms")
                assertTrue("${p.id} ${ch.no}: $ms ms", ms < 100)
            }
        }
    }
}
