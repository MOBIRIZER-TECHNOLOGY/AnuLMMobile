package ai.anulm.mobile

import org.junit.Assert.assertEquals
import org.junit.Test

/** The settings' list of the phone's voices (PhoneVoices), with the voices the OPPO keeps (23 Dec 2026). */
class PhoneVoicesTest {
    private val oppo = listOf("hi-in-x-hia-local", "hi-IN-language", "hi-in-x-hid-local", "hi-in-x-hic-local", "hi-in-x-hie-local").map { PhoneVoices.V(it, "hi", "IN") } +
        listOf("en-gb-x-gba-local", "en-gb-x-rjs-local", "en-gb-x-gbg-local", "en-GB-language", "en-gb-x-gbd-local").map { PhoneVoices.V(it, "en", "GB") } +
        listOf("en-us-x-tpf-local", "en-US-language").map { PhoneVoices.V(it, "en", "US") }

    @Test fun offersEachLanguagesOwnVoicesUkEnglishOnly() {
        assertEquals(listOf("hi-in-x-hia-local", "hi-in-x-hic-local", "hi-in-x-hid-local", "hi-in-x-hie-local"), PhoneVoices.choices("hi", oppo))
        assertEquals(listOf("en-gb-x-gba-local", "en-gb-x-gbd-local", "en-gb-x-gbg-local", "en-gb-x-rjs-local"), PhoneVoices.choices("en", oppo))
        // no UK voice: any English one; only "…-language": that one
        assertEquals(listOf("en-us-x-tpf-local"), PhoneVoices.choices("en", oppo.filter { it.country == "US" }))
        assertEquals(listOf("hi-IN-language"), PhoneVoices.choices("hi", listOf(PhoneVoices.V("hi-IN-language", "hi", "IN"))))
    }

    @Test fun shortNamesAndStoredNames() {
        assertEquals("gbg", PhoneVoices.short("en-gb-x-gbg-local"))
        assertEquals("hi-IN-language", PhoneVoices.short("hi-IN-language"))
        assertEquals("hi-in-x-hie-local", PhoneVoices.clean("hi-in-x-hie-local"))
        assertEquals("", PhoneVoices.clean("a b")); assertEquals("", PhoneVoices.clean(null))
    }

    @Test fun picksAreKeptAndNothingPickedLetsTheAppPick() {
        val kv = MapKeyValue()
        val store = ProfileStore(kv)
        assertEquals(emptyMap<String, String>(), PhoneVoices.picked(store.load()))
        store.save(store.load().copy(phoneVoiceEn = "en-gb-x-gbg-local"))
        assertEquals(mapOf("en" to "en-gb-x-gbg-local"), PhoneVoices.picked(store.load()))
    }
}
