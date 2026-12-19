package ai.anulm.mobile

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * The Lottie files the app plays (assets/lottie, made by tools/lottie/make_lottie.py) keep their contract with the
 * code: a marker for every [AnuMood], states that never show through each other, the "speak_mouth" group the app
 * scales, and well-formed layers. A designer's anu.json has to pass the same test.
 */
class LottieArtTest {
    private fun file(name: String) = JSONObject(File("src/main/assets/lottie/$name").readText())

    private fun layers(j: JSONObject): List<JSONObject> = j.getJSONArray("layers").let { a -> (0 until a.length()).map { a.getJSONObject(it) } }

    @Test fun everyFileIsWellFormed() {
        for (name in listOf(LottieArt.ANU, LottieArt.STAR, LottieArt.TROPHY)) {
            val j = file(name)
            assertEquals(name, 512, j.getInt("w")); assertEquals(name, 512, j.getInt("h"))
            assertTrue(name, j.getInt("fr") > 0 && j.getInt("op") > j.getInt("ip"))
            val ls = layers(j)
            assertTrue(name, ls.isNotEmpty())
            val ids = ls.map { it.getInt("ind") }
            assertEquals("$name: layer ids are unique", ids.size, ids.toSet().size)
            for (l in ls) {
                if (l.has("parent")) assertTrue("$name: ${l.getString("nm")} has its parent", l.getInt("parent") in ids)
                assertTrue("$name: ${l.getString("nm")} inside the file", l.getInt("ip") >= 0 && l.getInt("op") <= j.getInt("op"))
            }
        }
    }

    @Test fun anuHasAMarkerPerMoodAndTheStatesDoNotOverlap() {
        val j = file(LottieArt.ANU)
        val m = j.getJSONArray("markers").let { a -> (0 until a.length()).map { a.getJSONObject(it) } }
        val byName = m.associateBy { it.getString("cm") }
        for (mood in AnuMood.entries) assertNotNull("marker for $mood", byName[mood.marker])
        val spans = m.map { it.getInt("tm") to it.getInt("tm") + it.getInt("dr") }.sortedBy { it.first }
        spans.zipWithNext().forEach { (a, b) -> assertTrue("markers $a and $b overlap", a.second < b.first) }
        // each layer lives inside one state, so a loop never shows a neighbour's shapes
        for (l in layers(j)) {
            val (ip, op) = l.getInt("ip") to l.getInt("op")
            assertTrue("${l.getString("nm")} sits in one state", spans.any { (s, e) -> ip >= s && op <= e + 1 })
        }
    }

    @Test fun theSpeakingMouthIsThereForTheAppToMove() {
        fun groups(a: JSONArray): List<JSONObject> = (0 until a.length()).map { a.getJSONObject(it) }
            .flatMap { s -> if (s.optString("ty") == "gr") listOf(s) + groups(s.getJSONArray("it")) else emptyList() }
        val speak = layers(file(LottieArt.ANU)).filter { it.getString("nm").startsWith("speak") && it.has("shapes") }
        assertTrue(speak.any { l -> groups(l.getJSONArray("shapes")).any { it.getString("nm") == "speak_mouth" } })
    }

    @Test fun mouthScaleMatchesTheDrawing() {
        val shut = LottieArt.mouthScale(0f); val open = LottieArt.mouthScale(1f)
        assertEquals(0.75f, shut.scaleX, 1e-4f); assertEquals(0.25f, shut.scaleY, 1e-4f)
        assertEquals(1f, open.scaleX, 1e-4f); assertEquals(1f, open.scaleY, 1e-4f)
        assertEquals(open.scaleY, LottieArt.mouthScale(3f).scaleY, 1e-4f)    // held inside 0..1
    }
}
