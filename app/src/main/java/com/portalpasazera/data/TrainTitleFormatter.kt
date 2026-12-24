package com.portalpasazera.data

/**
 * Builds the train title shown in lists and details.
 *
 * Commercial names are kept verbatim (including parentheses such as
 * "Berlin Warszawa Express (BWE)"), while stray separators, repeated dots and
 * empty brackets are cleaned up so no " · · " or "()" leftovers appear.
 */
object TrainTitleFormatter {

    fun format(number: String, name: String?, nameFirst: Boolean): String {
        val numberPart = number.trim()
        val namePart = cleanName(name)
        return when {
            namePart == null -> numberPart
            numberPart.isEmpty() -> namePart
            nameFirst -> "$namePart · $numberPart"
            else -> "$numberPart · $namePart"
        }
    }

    fun cleanName(raw: String?): String? {
        if (raw == null) return null
        var text = raw.trim()
        if (text.isEmpty()) return null
        // Normalize separators and drop empty parentheses / dangling dots.
        text = text.replace(Regex("""\s*·\s*"""), " · ")
        text = text.replace(Regex("""(·\s*)+·"""), " · ")
        text = text.replace(Regex("""\(\s*\)"""), "")
        text = text.replace(Regex("""\s{2,}"""), " ")
        text = text.trim(' ', '·', ',', '-')
        return text.ifBlank { null }
    }
}
