package ai.anulm.mobile

/**
 * The app writes and says UK English (Pawan, 22 Dec 2026: "colour, favourite"); a child who writes or says the US form ("favorite",
 * "math") is right too. [uk] folds a US spelling to the UK one, so both match: the ear writes US spellings ("color" for a spoken
 * "colour"). Whole words only, from a fixed list and a few endings of it ("colors", "favorites").
 */
object UkEnglish {
    private val WORDS = mapOf(
        "color" to "colour", "favor" to "favour", "favorite" to "favourite", "honor" to "honour", "labor" to "labour", "neighbor" to "neighbour",
        "behavior" to "behaviour", "flavor" to "flavour", "humor" to "humour", "rumor" to "rumour", "harbor" to "harbour", "vapor" to "vapour",
        "odor" to "odour", "armor" to "armour", "savior" to "saviour", "colorful" to "colourful", "neighborhood" to "neighbourhood",
        "center" to "centre", "meter" to "metre", "liter" to "litre", "theater" to "theatre", "fiber" to "fibre", "kilometer" to "kilometre",
        "centimeter" to "centimetre", "millimeter" to "millimetre",
        "organize" to "organise", "recognize" to "recognise", "realize" to "realise", "memorize" to "memorise", "apologize" to "apologise",
        "analyze" to "analyse", "math" to "maths", "mom" to "mum", "gray" to "grey", "jewelry" to "jewellery", "aluminum" to "aluminium",
        "defense" to "defence", "traveling" to "travelling", "traveled" to "travelled", "traveler" to "traveller", "cozy" to "cosy",
        "pajamas" to "pyjamas", "mustache" to "moustache", "plow" to "plough")

    /** [w] (lower case) in its UK spelling; the word itself when it has no other. */
    fun uk(w: String): String {
        WORDS[w]?.let { return it }
        for (end in listOf("s", "ed", "ing", "es")) if (w.endsWith(end)) WORDS[w.dropLast(end.length)]?.let { return it + end }
        return w
    }
}
