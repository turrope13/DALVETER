package ru.dikora.app.data.ai

import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AiFuzzyWorkBoundTest {
    @Test fun thresholdsRemainQueryLengthDependent() {
        assertTrue(AiFuzzyMatcher.matchesFuzzy("рак", "рак"))
        assertFalse(AiFuzzyMatcher.matchesFuzzy("рак", "лак"))
        assertTrue(AiFuzzyMatcher.matchesFuzzy("блесна", "блеса"))
        assertFalse(AiFuzzyMatcher.matchesFuzzy("блёна", "блесна"))
        assertTrue(AiFuzzyMatcher.matchesFuzzy("палатка", "палтака"))
        assertFalse(AiFuzzyMatcher.matchesFuzzy("палатка", "пала"))
    }

    @Test fun boundedPredicateAgreesWithExactDistanceOnDeterministicCorpus() {
        val random = Random(337)
        val alphabet = "абвеёяaqz12"
        repeat(2_000) { run ->
            val query = buildString {
                repeat(random.nextInt(0, 32)) { append(alphabet[random.nextInt(alphabet.length)]) }
            }
            val variant = if (run % 4 == 0) {
                buildString { repeat(random.nextInt(0, 32)) { append(alphabet[random.nextInt(alphabet.length)]) } }
            } else {
                val edited = StringBuilder(query)
                repeat(random.nextInt(0, 5)) {
                    val pos = random.nextInt(0, edited.length + 1)
                    val ch = alphabet[random.nextInt(alphabet.length)]
                    when (random.nextInt(3)) {
                        0 -> edited.insert(pos, ch)
                        1 -> if (pos < edited.length) edited.deleteCharAt(pos)
                        2 -> if (pos < edited.length) edited.setCharAt(pos, ch)
                    }
                }
                edited.toString()
            }
            val tolerance = when (query.length) {
                in 0..3 -> 0
                in 4..6 -> 1
                else -> 2
            }
            assertEquals("query=[$query] variant=[$variant]", AiFuzzyMatcher.distance(query, variant) <= tolerance,
                AiFuzzyMatcher.matchesFuzzy(query, variant))
        }
    }

    @Test(timeout = 5_000)
    fun longNearMatchesStayWithinBoundWithoutAQuadraticScan() {
        val query = "а".repeat(64_000)
        val within = query.replaceRange(25_000, 25_001, "б").replaceRange(63_998, 63_999, "в")
        val outside = within.replaceRange(63_999, 64_000, "г")
        assertTrue(AiFuzzyMatcher.matchesFuzzy(query, within))
        assertFalse(AiFuzzyMatcher.matchesFuzzy(query, outside))
    }
}
