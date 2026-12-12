package dev.bolokit

import org.junit.Assert.assertEquals
import org.junit.Test

class VoskJsonTest {
    @Test fun readsHindiText() {
        assertEquals("नमस्ते आप कैसे हैं", VoskJson.field("{\n  \"text\" : \"नमस्ते आप कैसे हैं\"\n}", "text"))
    }

    @Test fun readsPartial() {
        assertEquals("आज मौसम", VoskJson.field("{\"partial\" : \"आज मौसम\"}", "partial"))
    }

    @Test fun decodesEscapes() {
        assertEquals("a\"b\\c\nनम", VoskJson.field("{\"text\":\"a\\\"b\\\\c\\n\\u0928\\u092e\"}", "text"))
    }

    @Test fun missingFieldIsEmpty() {
        assertEquals("", VoskJson.field("{\"partial\" : \"\"}", "text"))
        assertEquals("", VoskJson.field("", "text"))
    }
}
