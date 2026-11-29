package com.anohini.letter.kiosk.letter

/*
 * A small, strict JSON reader for the scene answer: objects, arrays and strings only, which is
 * all a scene holds. Anything else (numbers, true/false/null, comments, unquoted keys, a
 * trailing comma, a repeated key, text after the value) is not a scene answer. Pure Kotlin,
 * so it runs in JVM unit tests and needs no extra dependency.
 */

/** A scene answer is never nested deeper than an object holding a list. */
private const val MAX_DEPTH = 4

/** A JSON value a scene answer can hold. */
internal sealed interface SceneJson {
    data class Text(val value: String) : SceneJson
    data class Items(val values: List<SceneJson>) : SceneJson
    data class Fields(val values: Map<String, SceneJson>) : SceneJson
}

private data class Read<out T>(val value: T, val end: Int)

private class NotSceneJson : IllegalArgumentException("Not a scene answer")

/** [text] as one JSON value of objects, arrays and strings, with only whitespace around it; null otherwise. */
internal fun parseSceneJson(text: String): SceneJson? =
    try {
        val read = readValue(text, 0, 0)
        read.value.takeIf { skipSpace(text, read.end) == text.length }
    } catch (e: NotSceneJson) {
        null
    }

private fun readValue(text: String, start: Int, depth: Int): Read<SceneJson> {
    if (depth > MAX_DEPTH) throw NotSceneJson()
    val at = skipSpace(text, start)
    return when (text.getOrNull(at)) {
        '{' -> readObject(text, at + 1, depth)
        '[' -> readArray(text, at + 1, depth)
        '"' -> readString(text, at + 1).let { Read(SceneJson.Text(it.value), it.end) }
        else -> throw NotSceneJson()
    }
}

private fun readObject(text: String, start: Int, depth: Int): Read<SceneJson> {
    var at = skipSpace(text, start)
    if (text.getOrNull(at) == '}') return Read(SceneJson.Fields(emptyMap()), at + 1)
    var fields = emptyMap<String, SceneJson>()
    while (true) {
        at = skipSpace(text, at)
        if (text.getOrNull(at) != '"') throw NotSceneJson()
        val key = readString(text, at + 1)
        if (key.value in fields) throw NotSceneJson()
        at = skipSpace(text, key.end)
        if (text.getOrNull(at) != ':') throw NotSceneJson()
        val value = readValue(text, at + 1, depth + 1)
        fields = fields + (key.value to value.value)
        at = skipSpace(text, value.end)
        when (text.getOrNull(at)) {
            ',' -> at++
            '}' -> return Read(SceneJson.Fields(fields), at + 1)
            else -> throw NotSceneJson()
        }
    }
}

private fun readArray(text: String, start: Int, depth: Int): Read<SceneJson> {
    var at = skipSpace(text, start)
    if (text.getOrNull(at) == ']') return Read(SceneJson.Items(emptyList()), at + 1)
    var items = emptyList<SceneJson>()
    while (true) {
        val item = readValue(text, at, depth + 1)
        items = items + item.value
        at = skipSpace(text, item.end)
        when (text.getOrNull(at)) {
            ',' -> at++
            ']' -> return Read(SceneJson.Items(items), at + 1)
            else -> throw NotSceneJson()
        }
    }
}

/** The string starting after its opening quote at [start]. */
private fun readString(text: String, start: Int): Read<String> {
    val out = StringBuilder()
    var at = start
    while (true) {
        val c = text.getOrNull(at) ?: throw NotSceneJson()
        when {
            c == '"' -> return Read(out.toString(), at + 1)
            c == '\\' -> readEscape(text, at + 1).let { escaped ->
                out.append(escaped.value)
                at = escaped.end
            }
            c < ' ' -> throw NotSceneJson()
            else -> {
                out.append(c)
                at++
            }
        }
    }
}

private fun readEscape(text: String, at: Int): Read<Char> = when (val c = text.getOrNull(at)) {
    '"', '\\', '/' -> Read(c, at + 1)
    'b' -> Read('\b', at + 1)
    'f' -> Read('\u000C', at + 1)
    'n' -> Read('\n', at + 1)
    'r' -> Read('\r', at + 1)
    't' -> Read('\t', at + 1)
    'u' -> {
        val hex = text.substring(at + 1, minOf(at + 5, text.length))
        val code = hex.takeIf { it.length == 4 && it.all(::isHexDigit) }?.toInt(16) ?: throw NotSceneJson()
        Read(code.toChar(), at + 5)
    }
    else -> throw NotSceneJson()
}

private fun isHexDigit(c: Char): Boolean = c in '0'..'9' || c in 'a'..'f' || c in 'A'..'F'

private fun skipSpace(text: String, start: Int): Int {
    var at = start
    while (at < text.length && text[at] in " \t\n\r") at++
    return at
}
