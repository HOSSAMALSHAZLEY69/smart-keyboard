package com.hossamalshazly.smartkeyboard

/** What a key does when it is tapped. */
enum class KeyType { CHAR, SHIFT, BACKSPACE, ENTER, SPACE, LANG, SYMBOLS, PANEL, VOICE, COMMA }

data class Key(
    val label: String,
    val output: String = label,
    val type: KeyType = KeyType.CHAR,
    val weight: Float = 1f
)

/**
 * Key maps for the two languages, laid out the way the user approved them:
 * Gboard shaped rows, a number row on top, delete on the second row, and a
 * bottom row of symbols / comma / globe / space / dot / enter.
 */
object Layouts {

    private val ARABIC_LETTERS = listOf(
        listOf("ض", "ص", "ث", "ق", "ف", "غ", "ع", "ه", "خ", "ح", "ج"),
        listOf("ش", "س", "ي", "ب", "ل", "ا", "ت", "ن", "م", "ك", "ط"),
        listOf("ذ", "ئ", "ء", "ؤ", "ر", "لا", "ى", "ة", "و", "ز", "ظ")
    )

    private val ENGLISH_LETTERS = listOf(
        listOf("q", "w", "e", "r", "t", "y", "u", "i", "o", "p"),
        listOf("a", "s", "d", "f", "g", "h", "j", "k", "l"),
        listOf("z", "x", "c", "v", "b", "n", "m")
    )

    private val ARABIC_DIGITS = listOf("١", "٢", "٣", "٤", "٥", "٦", "٧", "٨", "٩", "٠")
    private val LATIN_DIGITS = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0")

    private fun chars(keys: List<String>) = keys.map { Key(it) }

    fun rows(
        language: String,
        shifted: Boolean,
        symbolsPage: Boolean,
        showNumberRow: Boolean
    ): List<List<Key>> {
        val arabic = language == "ar"
        val rows = ArrayList<List<Key>>()

        if (showNumberRow) {
            rows.add(chars(if (arabic) ARABIC_DIGITS else LATIN_DIGITS))
        }

        if (symbolsPage) {
            rows.add(chars(listOf("@", "#", "$", "%", "&", "*", "-", "+", "(", ")")))
            rows.add(chars(listOf("\"", "'", ":", ";", "/", "?", "!", "\\", "|", "~")))
            rows.add(chars(listOf("[", "]", "{", "}", "<", ">", "=", "_", "^", "°")))
        } else if (arabic) {
            rows.add(chars(ARABIC_LETTERS[0]))
            val second = ArrayList(chars(ARABIC_LETTERS[1]))
            second.add(Key("⌫", type = KeyType.BACKSPACE, weight = 1.4f))
            rows.add(second)
            val third = ArrayList<Key>()
            third.add(Key("⇧", type = KeyType.SHIFT, weight = 1.4f))
            third.addAll(chars(ARABIC_LETTERS[2]))
            third.add(Key("⌫", type = KeyType.BACKSPACE, weight = 1.4f))
            rows.add(third)
        } else {
            rows.add(chars(if (shifted) ENGLISH_LETTERS[0].map { it.uppercase() } else ENGLISH_LETTERS[0]))
            val second = ArrayList(chars(if (shifted) ENGLISH_LETTERS[1].map { it.uppercase() } else ENGLISH_LETTERS[1]))
            second.add(Key("⌫", type = KeyType.BACKSPACE, weight = 1.5f))
            rows.add(second)
            val third = ArrayList<Key>()
            third.add(Key("⇧", type = KeyType.SHIFT, weight = 1.5f))
            third.addAll(chars(if (shifted) ENGLISH_LETTERS[2].map { it.uppercase() } else ENGLISH_LETTERS[2]))
            third.add(Key("⌫", type = KeyType.BACKSPACE, weight = 1.5f))
            rows.add(third)
        }

        rows.add(
            listOf(
                Key("؟123", type = KeyType.SYMBOLS, weight = 1.5f),
                Key(if (arabic) "،" else ",", type = KeyType.COMMA, weight = 1f),
                Key("🌐", type = KeyType.LANG, weight = 1.2f),
                Key(" ", " ", KeyType.SPACE, weight = 4.5f),
                Key(".", ".", KeyType.COMMA, weight = 1f),
                Key("⏎", "\n", KeyType.ENTER, weight = 1.5f)
            )
        )
        return rows
    }

}
