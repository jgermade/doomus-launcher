package com.doomus.launcher.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AppFilterParserTest {

    @Test
    fun parse_resolvesExactComponentRelativeClassAndPackageFallback() {
        val xml = """
            <?xml version="1.0" encoding="utf-8"?>
            <resources>
                <item component="ComponentInfo{com.whatsapp/com.whatsapp.Main}" drawable="ic_whatsapp" />
                <item component="ComponentInfo{com.example.notes/.MainActivity}" drawable="ic_notes" />
                <item component="ComponentInfo{com.example.camera/com.example.camera.OldEntry}" drawable="ic_camera" />
            </resources>
        """.trimIndent()

        val index = AppFilterParser.parse(xml)

        // Exact component match
        assertEquals(
            "ic_whatsapp",
            index.resolveDrawableName(ComponentKey("com.whatsapp", "com.whatsapp.Main", 0L)),
        )
        // Relative class name expanded against package
        assertEquals(
            "ic_notes",
            index.resolveDrawableName(ComponentKey("com.example.notes", "com.example.notes.MainActivity", 0L)),
        )
        // Different activity in same package falls back to package entry
        assertEquals(
            "ic_camera",
            index.resolveDrawableName(ComponentKey("com.example.camera", "com.example.camera.NewEntry", 0L)),
        )
        // Unknown package returns null
        assertNull(
            index.resolveDrawableName(ComponentKey("com.unknown.app", "Main", 0L)),
        )
    }
}
