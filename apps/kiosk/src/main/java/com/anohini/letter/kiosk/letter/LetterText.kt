package com.anohini.letter.kiosk.letter

/** A letter keeps at most this many sentences (Ano's voice: 3 to 5 short ones). */
const val LETTER_MAX_SENTENCES = 5

/** A letter is cut to at most this many characters (sentence by sentence, keeping the last). */
const val LETTER_MAX_CHARS = 600

private val IGNORE_CASE = setOf(RegexOption.IGNORE_CASE)
private val WHITESPACE = Regex("\\s+")
private val FENCE = Regex("^`{3,}.*$")
private val TITLE = Regex("^(#.*|(\\*\\*|__)[^*_]+(\\*\\*|__):?)$")
private val GREETING = Regex("^(dear|hello|hi|good (morning|evening))\\b[^.!?]*,$", IGNORE_CASE)
private val HEADING_MARK = Regex("^#+\\s*")
private val LIST_MARKER = Regex("^([-*\u2022]|\\d+[.)])\\s+")
private val EMPHASIS = Regex("\\*+|_{2,}")
private val LABEL = Regex(
    "^(here('s| is) (the |a |your |today's |tonight's )?(short |little )?letter[^:]*|(today's |tonight's |the )?letter)\\s*:\\s*",
    IGNORE_CASE
)
private const val SIGN_OFF_WORDS = "warmly|love|with love|lots of love|best wishes|best|yours|yours truly|kind regards|" +
    "regards|sincerely|with warmth|from"
private val SIGN_OFF_LINE = Regex("^[-\u2013\u2014~\\s]*(($SIGN_OFF_WORDS)\\s*,?\\s*)?(ano)?[.!]?$", IGNORE_CASE)
private val INLINE_SIGN_OFF = Regex("\\s*([-\u2013\u2014~]\\s*|\\b($SIGN_OFF_WORDS)\\s*,?\\s*)ano[.!]?$", IGNORE_CASE)
private val SENTENCE_BREAK = Regex("(?<=[.!?\u2026][\"\u201D\u2019')]?)\\s+")
private val FINISHED = Regex("[.!?\u2026][\"\u201D\u2019')]?$")
private const val DOUBLE_QUOTES = "\"\u201C\u201D"
private const val CLOSING_MARKS = "\"\u201D\u2019')"

/** A sentence about the model itself or the answer, not the day ("Sure! Here is the letter."). */
private val META = Regex(
    "^((sure|okay|ok|certainly|of course)\\b|here('s| is) (the |a |your |today's |tonight's )?(short |little )?letter\\b)",
    IGNORE_CASE
)

/** Asks the family to do something: a request, advice, or a question to them. */
private val TASK_PATTERNS = listOf(
    "^(please|call|phone|ask|check|remember|try|consider|visit|send|tell|let (her|him|them)|give|reach out|" +
        "make sure|be sure|don't|do not|why not|why don't|how about|maybe you|perhaps you|you)\\b",
    "\\bplease\\b",
    "\\byou (should|could|might|may|can|will|would|need|must)\\b",
    "\\bit (might|would|could|may) be (nice|good|lovely|worth|a good idea)\\b",
    "\\b(it's|it is) (worth|a good idea)\\b",
    "\\bremember to\\b",
    "\\bgive (her|him|them) a (quick )?(call|ring)\\b",
    "\\bcheck (on|in on|in with) (her|him|them)\\b",
    "\\breach out\\b",
    "\\bworth (a call|calling|asking|a visit)\\b"
).map { Regex(it, IGNORE_CASE) }

/**
 * Words a letter never uses (docs/experience.md, promises 3 and "What Ano never does"):
 * private moments (bath, dressing, toilet, bedroom), health and safety, mood and faces.
 * A sentence with one of them is dropped; falling asleep on the sofa is not a fall.
 */
private val OFF_LIMITS = Regex(
    "\\b(" +
        "bath|baths|bathe|bathed|bathing|bathroom|shower|showers|showered|showering|toilet|toilets|" +
        "undress|undressed|undressing|naked|nude|underwear|bedroom|getting dressed|got dressed|" +
        "changing clothes|changed clothes|" +
        "medicine|medicines|medication|medications|pill|pills|doctor|doctors|hospital|clinic|sick|illness|" +
        "unwell|ill|pain|painful|hurt|hurts|injured|injury|dizzy|emergency|health|healthy|" +
        "(fell|fall|falls|fallen|falling)(?!\\s+asleep)|" +
        "happy|happily|sad|sadly|lonely|upset|worried|worry|anxious|angry|depressed|tired|exhausted|bored|" +
        "mood|cheerful|smile|smiled|smiles|smiling|frown|frowned|frowning|cry|cried|crying|tears|expression" +
        ")\\b",
    IGNORE_CASE
)

/**
 * Normalizes raw model output into the letter's one paragraph, or null when nothing usable
 * remains (the next tier is then tried):
 * - drops code fences, a title, a preamble ("Here is the letter:"), a greeting, a signature
 *   (the app signs as Ano), markdown and list markers, and wrapping quotes;
 * - joins the lines into one paragraph of single-spaced sentences;
 * - drops an unfinished last sentence (cut off by the token limit), sentences that ask the
 *   family to do something or ask them a question, and sentences with off-limits words;
 * - keeps at most [maxSentences] (the first ones and the last, which is the thing to talk
 *   about) and at most [maxChars] characters (dropping sentences before the last; a single
 *   sentence over the cap is cut at a word and ends with an ellipsis).
 */
fun cleanLetter(raw: String?, maxSentences: Int = LETTER_MAX_SENTENCES, maxChars: Int = LETTER_MAX_CHARS): String? {
    if (raw == null) return null
    val sentences = finishedSentences(paragraph(raw)) ?: return null
    val kept = sentences.filterNot { isMeta(it) || isTaskLike(it) || isOffLimits(it) }
    if (kept.isEmpty()) return null
    return fitChars(capSentences(kept, maxSentences), maxChars).takeIf { text -> text.any(Char::isLetterOrDigit) }
}

/** True for a sentence that asks the family to do something, or asks them a question. */
fun isTaskLike(sentence: String): Boolean {
    val text = sentence.trim().trimStart('"', '\u201C', '\'', '\u2018')
    return text.trimEnd(*CLOSING_MARKS.toCharArray()).endsWith("?") || TASK_PATTERNS.any { it.containsMatchIn(text) }
}

/** True for a sentence about private moments, health or safety, mood or faces. */
fun isOffLimits(sentence: String): Boolean = OFF_LIMITS.containsMatchIn(sentence)

private fun isMeta(sentence: String): Boolean = META.containsMatchIn(sentence.trim())

/** The body lines joined into one single-spaced paragraph, without the wrapping around it. */
private fun paragraph(raw: String): String {
    val lines = raw.lines().map(String::trim).filter { it.isNotEmpty() && !FENCE.matches(it) }
    val body = lines.dropWhile(::isPreambleLine).dropLastWhile(::isSignOffLine)
        .map { it.replace(HEADING_MARK, "").replace(LIST_MARKER, "") }
    val joined = body.joinToString(" ").replace(EMPHASIS, "").replace(WHITESPACE, " ").trim()
    return stripQuotes(joined.replace(LABEL, "").replace(INLINE_SIGN_OFF, "").trim())
}

private fun isPreambleLine(line: String): Boolean =
    line.endsWith(":") || TITLE.matches(line) || GREETING.matches(line)

private fun isSignOffLine(line: String): Boolean = SIGN_OFF_LINE.matches(line.replace(EMPHASIS, "").trim())

/** Removes quotes around the whole text, and a lone double quote at either end. */
private fun stripQuotes(text: String): String {
    var current = text
    while (current.length >= 2 && isWrapped(current)) current = current.substring(1, current.length - 1).trim()
    if (current.count { it in DOUBLE_QUOTES } == 1) current = current.trim { it in DOUBLE_QUOTES }.trim()
    return current
}

private fun isWrapped(text: String): Boolean {
    val first = text.first()
    val last = text.last()
    return (first in DOUBLE_QUOTES && last in DOUBLE_QUOTES) ||
        (first == '\'' && last == '\'') ||
        (first == '\u2018' && last == '\u2019')
}

/**
 * The sentences of [text]; an unfinished last one is dropped, or, when it is the only
 * one, finished with a full stop. Null when there is nothing.
 */
private fun finishedSentences(text: String): List<String>? {
    val sentences = text.split(SENTENCE_BREAK).map(String::trim).filter(String::isNotEmpty)
    return when {
        sentences.isEmpty() -> null
        FINISHED.containsMatchIn(sentences.last()) -> sentences
        sentences.size > 1 -> sentences.dropLast(1)
        else -> listOf(sentences.single().trimEnd(',', ';', ':', '-', ' ') + ".")
    }
}

/** The first sentences and the last (the thing to talk about), [max] in all. */
private fun capSentences(sentences: List<String>, max: Int): List<String> =
    if (sentences.size <= max || max < 2) sentences.take(max.coerceAtLeast(1)) else sentences.take(max - 1) + sentences.last()

/** Drops sentences before the last until the letter fits [maxChars]; one long sentence is cut at a word. */
private fun fitChars(sentences: List<String>, maxChars: Int): String {
    var kept = sentences
    while (kept.size > 1 && kept.joinToString(" ").length > maxChars) kept = kept.dropLast(2) + kept.last()
    val text = kept.joinToString(" ")
    if (text.length <= maxChars) return text
    val cut = text.take(maxChars - 1).substringBeforeLast(' ').trimEnd(',', ';', ':', '-', ' ')
    return "$cut\u2026"
}
