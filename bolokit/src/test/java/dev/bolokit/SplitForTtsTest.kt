package dev.bolokit

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SplitForTtsTest {
    @Test fun shortTextIsOnePiece() {
        assertEquals(listOf("नमस्ते"), HindiSpeaker.splitForTts("नमस्ते", 4000))
    }

    @Test fun splitsAtHindiFullStop() {
        val parts = HindiSpeaker.splitForTts("पहला वाक्य। दूसरा वाक्य। तीसरा।", 14)
        assertEquals(listOf("पहला वाक्य।", "दूसरा वाक्य।", "तीसरा।"), parts)
    }

    @Test fun neverExceedsLimitAndKeepsAllWords() {
        val text = (1..200).joinToString(" ") { "शब्द$it" } + "।"
        val parts = HindiSpeaker.splitForTts(text, 50)
        assertTrue(parts.all { it.length <= 50 })
        assertEquals(text.split(" ").size, parts.joinToString(" ").split(" ").size)
    }
}
