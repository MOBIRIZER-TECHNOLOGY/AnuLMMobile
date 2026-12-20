package ai.anulm.mobile

import ai.anulm.mobile.Basics.Made
import ai.anulm.mobile.Basics.Text2
import kotlin.random.Random

/**
 * Word problems for [Basics]: the numbers of a plain question put into a small story. The first step says how to tell
 * which sum it is, and the sum a child picks by mistake (adding where one takes away) is among the choices.
 * In a story {a} is the question's first number and {b} the second.
 */
internal object BasicsStories {
    private class Story(val hi: String, val en: String, val clueHi: String, val clueEn: String)

    private val ADD = listOf(
        Story("रीना के पास {a} कंचे थे। उसे {b} और मिले। अब उसके पास कितने कंचे हैं?", "Reena had {a} marbles. She got {b} more. How many marbles does she have now?", "और मिले, यानी जोड़ो: {a} + {b}", "Got more, so add: {a} + {b}"),
        Story("एक पेड़ पर {a} आम हैं और दूसरे पेड़ पर {b}। दोनों पर मिलाकर कितने आम हैं?", "One tree has {a} mangoes and another has {b}. How many mangoes are there in all?", "दोनों मिलाकर, यानी जोड़ो: {a} + {b}", "In all, so add: {a} + {b}"),
        Story("मेले में सुबह {a} लोग आए और शाम को {b} लोग। पूरे दिन में कितने लोग आए?", "{a} people came to the fair in the morning and {b} in the evening. How many came that day?", "पूरे दिन के, यानी दोनों जोड़ो: {a} + {b}", "The whole day, so add both: {a} + {b}"))
    private val SUB = listOf(
        Story("दुकान में {a} पतंगें थीं। उनमें से {b} बिक गईं। कितनी पतंगें बचीं?", "A shop had {a} kites. {b} of them were sold. How many kites are left?", "बिक गईं, यानी घटाओ: {a} - {b}", "Sold, so take away: {a} - {b}"),
        Story("एक किताब में {a} पन्ने हैं। मोहन ने {b} पन्ने पढ़ लिए। कितने पन्ने बाकी हैं?", "A book has {a} pages. Mohan has read {b} of them. How many pages are still to read?", "बाकी कितने, यानी घटाओ: {a} - {b}", "Still to read, so take away: {a} - {b}"),
        Story("रीना के पास {a} रुपये हैं और सोनू के पास {b} रुपये। रीना के पास कितने रुपये ज़्यादा हैं?", "Reena has {a} rupees and Sonu has {b} rupees. How many more rupees does Reena have?", "कितने ज़्यादा, यानी घटाकर अंतर देखो: {a} - {b}", "How many more, so take away to see the difference: {a} - {b}"))
    private val MUL = listOf(
        Story("एक डिब्बे में {a} पेंसिलें हैं। ऐसे {b} डिब्बों में कुल कितनी पेंसिलें हैं?", "One box has {a} pencils. How many pencils are there in {b} such boxes?", "हर डिब्बे में बराबर, और {b} डिब्बे: गुणा करो: {a} × {b}", "The same in each, and {b} boxes, so multiply: {a} × {b}"),
        Story("एक टिकट {a} रुपये का है। ऐसे {b} टिकट कितने रुपये के होंगे?", "One ticket costs {a} rupees. How many rupees do {b} such tickets cost?", "एक का दाम पता है, कई का चाहिए: गुणा करो: {a} × {b}", "You know the price of one and want many, so multiply: {a} × {b}"),
        Story("एक कतार में {a} पौधे हैं। ऐसी {b} कतारों में कुल कितने पौधे हैं?", "One row has {a} plants. How many plants are there in {b} such rows?", "हर कतार में बराबर, और {b} कतारें: गुणा करो: {a} × {b}", "The same in each, and {b} rows, so multiply: {a} × {b}"))
    private val DIV = listOf(
        Story("{a} लड्डू {b} बच्चों में बराबर बाँटने हैं। हर बच्चे को कितने लड्डू मिलेंगे?", "{a} laddoos are shared equally among {b} children. How many does each child get?", "बराबर बाँटना, यानी भाग: {a} ÷ {b}", "Share equally, so divide: {a} ÷ {b}"),
        Story("{a} कुर्सियाँ {b} बराबर कतारों में लगानी हैं। हर कतार में कितनी कुर्सियाँ होंगी?", "{a} chairs are put in {b} equal rows. How many chairs are in each row?", "बराबर कतारें, यानी भाग: {a} ÷ {b}", "Equal rows, so divide: {a} ÷ {b}"),
        Story("{b} एक जैसी कलम {a} रुपये की हैं। एक कलम कितने रुपये की है?", "{b} pens of the same kind cost {a} rupees. How many rupees does one pen cost?", "कई का दाम पता है, एक का चाहिए: भाग दो: {a} ÷ {b}", "You know the price of many and want one, so divide: {a} ÷ {b}"))
    private val FRAC = listOf(
        Story("रीना ने रोटी का {a} हिस्सा खाया और सोनू ने उसी रोटी का {b} हिस्सा। दोनों ने मिलाकर कितना हिस्सा खाया?", "Reena ate {a} of a roti and Sonu ate {b} of the same roti. What part did they eat together?", "दोनों मिलाकर, यानी जोड़ो: {a} + {b}", "Together, so add: {a} + {b}"))
    private val DEC = listOf(
        Story("एक डोरी {a} मीटर लंबी है और दूसरी {b} मीटर। दोनों जोड़कर कितने मीटर हुईं?", "One string is {a} metres long and another is {b} metres. How many metres are they together?", "दोनों की लंबाई जोड़ो: {a} + {b}", "Add the two lengths: {a} + {b}"))
    private val PCT = listOf(
        Story("{b} रुपये की कमीज़ पर {a}% छूट है। छूट कितने रुपये की है?", "A shirt of {b} rupees has {a}% off. How many rupees are taken off?", "छूट यानी {b} का {a}%", "The part taken off is {a}% of {b}"),
        Story("स्कूल में {b} बच्चे हैं। उनमें से {a}% साइकिल से आते हैं। कितने बच्चे साइकिल से आते हैं?", "A school has {b} children. {a}% of them come by bicycle. How many children come by bicycle?", "यानी {b} का {a}%", "That is {a}% of {b}"))

    private val BY_SKILL = mapOf("add" to ADD, "add_carry" to ADD, "sub" to SUB, "sub_borrow" to SUB, "tables" to MUL, "mul" to MUL, "big_mul" to MUL,
        "div" to DIV, "long_div" to DIV, "add_frac" to FRAC, "dec" to DEC, "pct" to PCT)
    private val NUMBER = Regex("""\d+(?:[./]\d+)?""")

    /** The plain question [m] of skill [id] as a story; null for a skill that has none. */
    fun tell(id: String, m: Made, r: Random): Made? {
        val kind = BY_SKILL[id] ?: return null
        val (a, b) = NUMBER.findAll(m.q.en).map { it.value }.toList()
        val s = kind.random(r)
        fun fill(t: String) = t.replace("{a}", a).replace("{b}", b)
        val mixed = a.toIntOrNull()?.let { x -> b.toIntOrNull()?.let { y -> when (kind) { ADD -> x - y; SUB, MUL -> x + y; DIV -> x - y; else -> null } } }
        return Made(Text2(fill(s.hi), fill(s.en)), m.answer, listOfNotNull(mixed?.takeIf { it > 0 }?.toString()) + m.wrong, listOf(Text2(fill(s.clueHi), fill(s.clueEn))) + m.steps)
    }
}
