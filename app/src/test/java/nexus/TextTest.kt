package nexus

import org.junit.Assert.*
import org.junit.Test

class TextTest {
    @Test fun longTextIsSplit() = assertTrue(chunks("Hello there. ".repeat(200)).all { it.length <= 500 })
    @Test fun splitsMixedText() = assertEquals(listOf("Hello", "বাংলা 12", "bye"), segments("Hello বাংলা 12 bye"))
    @Test fun detectsLanguage() { assertTrue(isBengali("আমি ভালো আছি")); assertFalse(isBengali("I am fine")) }
}
