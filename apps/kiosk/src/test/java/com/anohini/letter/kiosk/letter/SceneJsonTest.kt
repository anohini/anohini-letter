package com.anohini.letter.kiosk.letter

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SceneJsonTest {

    @Test
    fun `objects, arrays and strings are read`() {
        assertEquals(
            SceneJson.Fields(
                mapOf(
                    "place" to SceneJson.Text("sofa"),
                    "objects" to SceneJson.Items(listOf(SceneJson.Text("cup"), SceneJson.Text("cushion"))),
                    "empty" to SceneJson.Items(emptyList()),
                    "nested" to SceneJson.Fields(emptyMap())
                )
            ),
            parseSceneJson(""" { "place" : "sofa", "objects": ["cup","cushion"], "empty": [ ], "nested": {} } """)
        )
    }

    @Test
    fun `string escapes are read`() {
        assertEquals(
            SceneJson.Text("a\"b\\c/d\be\u000Cf\ng\rh\tié"),
            parseSceneJson("\"a\\\"b\\\\c\\/d\\be\\ff\\ng\\rh\\ti\\u00E9\"")
        )
    }

    @Test
    fun `anything outside strict JSON of objects, arrays and strings is nothing`() {
        listOf(
            "",
            "   ",
            "1",
            "true",
            "null",
            "{\"a\": 1}",
            "{\"a\": null}",
            "{a: \"b\"}",
            "{'a': 'b'}",
            "{\"a\": \"b\",}",
            "[\"a\",]",
            "{\"a\": \"b\"} x",
            "{\"a\": \"b\"}{}",
            "{\"a\": \"b\", \"a\": \"c\"}",
            "{\"a\" \"b\"}",
            "\"unterminated",
            "\"bad \\x escape\"",
            "\"bad \\u12 escape\"",
            "\"bad \\u-001 escape\"",
            "\"raw\nline break\"",
            "// comment\n{}",
            "[[[[[[\"too deep\"]]]]]]"
        ).forEach { text -> assertNull(text, parseSceneJson(text)) }
    }
}
