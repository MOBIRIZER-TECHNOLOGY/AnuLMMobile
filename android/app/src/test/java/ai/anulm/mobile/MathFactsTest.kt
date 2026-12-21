package ai.anulm.mobile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MathFactsTest {
    private fun last(q: String, hi: Boolean = true) = MathFacts.solve(q, hi)?.substringAfterLast('\n')

    @Test fun unitPrice() {
        assertEquals("3 किलो = 20 × 3 = 60 रुपये", last("एक किलो आलू 20 रुपये का है। 3 किलो कितने का आएगा?"))
        assertEquals("7 pens cost ₹15 × 7 = ₹105", last("If 4 pens cost ₹60, how much do 7 pens cost?", false))
        assertEquals("5 kg cost ₹50 × 5 = ₹250", last("2 kg rice costs 100 rupees. How much will 5 kg cost?", false))
        assertNull(MathFacts.solve("मेरे पास 50 रुपये थे, 20 रुपये खर्च किए, कितने बचे?", true))     // two prices: not this rule
        assertNull(MathFacts.solve("3 किलो आलू 60 रुपये का है, 2 लीटर दूध कितने का?", true))        // two different things
    }

    @Test fun commonFactorsAndMultiples() {
        assertEquals("HCF(18, 24) = 6", last("18 और 24 का HCF क्या है?"))
        assertEquals("HCF(18, 24) = 6", last("18 और 24 का एचसीएफ क्या है"))
        assertEquals("LCM(4, 6) = 12", last("What is the LCM of 4 and 6?", false))
        assertNull(last("The HCF of two numbers is 6 and their LCM is 36. One is 12, find the other number.", false))
        assertNull(last("HCF किसे कहते हैं?"))
    }

    @Test fun rectangleAndSquare() {
        assertEquals("2 × (8 + 5) = 26 सेमी", last("एक आयत की लंबाई 8 सेमी और चौड़ाई 5 सेमी है, परिमाप कितना होगा?"))
        assertEquals("2 × (8 + 5) = 26 सेमी", last("एक आयक की लंबाई आठ सेमी और चौराई पांच सेमी है परमाप कितना होगा"))   // as the ear wrote it
        assertEquals("8 × 5 = 40 square cm", last("Find the area of a rectangle of length 8 cm and breadth 5 cm.", false))
        assertEquals("2 × (8 + 5) = 26 cm", last("A rectangle is 8 cm long and 5 cm wide. What is its perimeter?", false))
        assertEquals("4 × 7 = 28 सेमी", last("एक वर्ग की भुजा 7 सेमी है, परिमाप बताओ"))
        assertNull(last("आयत का परिमाप 26 सेमी और लंबाई 8 सेमी है, चौड़ाई कितनी है?"))
        assertNull(last("एक आयत की लंबाई 2 मीटर और चौड़ाई 50 सेमी है, परिमाप कितना होगा?"))
        assertNull(last("आयत की लंबाई 8 मीटर, चौड़ाई 5 मीटर, 10 रुपये प्रति मीटर से परिमाप पर बाड़ का खर्च?"))
        assertNull(last("परिमाप किसे कहते हैं?"))
    }

    @Test fun primes() {
        assertTrue(last("Is 9 a prime number?", false)!!.startsWith("No, 9"))
        assertTrue(last("क्या 13 अभाज्य संख्या है?")!!.startsWith("हाँ"))
        assertTrue(last("Is 1 a prime number?", false)!!.startsWith("No"))
        assertNull(last("What is a prime number?", false))
    }

    @Test fun examWorry() {
        assertNotNull(ExamWorry.reply("मुझे परीक्षा से डर लगता है, क्या करूँ?", true))
        assertNotNull(ExamWorry.reply("I am scared of my maths exam", false))
        assertNull(ExamWorry.reply("परीक्षा कब है?", true))
        assertNull(ExamWorry.reply("मुझे अँधेरे से डर लगता है", true))
    }
}
