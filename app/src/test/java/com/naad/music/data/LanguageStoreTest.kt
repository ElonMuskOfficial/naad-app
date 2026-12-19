package com.naad.music.data

import org.junit.Assert.assertEquals
import org.junit.Test

class LanguageStoreTest {
    @Test
    fun `choices are lowercase, each once, in order, and never empty`() {
        assertEquals(listOf("hindi", "punjabi"), LanguageStore.normalize(listOf(" Hindi", "punjabi", "HINDI", "")))
        assertEquals(LanguageStore.DEFAULT, LanguageStore.normalize(emptyList()))
    }

    @Test
    fun `the cookie value joins the languages with commas`() {
        assertEquals("hindi,english", LanguageStore.cookieValue(listOf("Hindi", "English")))
        assertEquals("hindi", LanguageStore.cookieValue(emptyList()))
    }
}
