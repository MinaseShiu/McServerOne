package com.mcserverone.app

import java.io.IOException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class CustomTemplateTest {
    @Test
    fun replacesAllPlaceholders() {
        val result = applyCustomTemplate(
            "https://example.com/{version}/{build}/{file}",
            fileName = "paper.jar",
            version = "1.21",
            build = "42"
        )
        assertEquals("https://example.com/1.21/42/paper.jar", result)
    }

    @Test
    fun acceptsUppercaseHttpsScheme() {
        val result = applyCustomTemplate("HTTPS://example.com/{file}", "a.jar", "1", "2")
        assertEquals("HTTPS://example.com/a.jar", result)
    }

    @Test
    fun rejectsNonHttpsTemplate() {
        assertThrows(IOException::class.java) {
            applyCustomTemplate("http://example.com/{file}", "a.jar", "1", "2")
        }
    }

    @Test
    fun rejectsTemplateWithoutFilePlaceholder() {
        assertThrows(IOException::class.java) {
            applyCustomTemplate("https://example.com/server.jar", "a.jar", "1", "2")
        }
    }
}
