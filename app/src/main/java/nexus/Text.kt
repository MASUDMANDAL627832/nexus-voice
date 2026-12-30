package nexus

fun chunks(text: String, max: Int = 500): List<String> {
    val out = mutableListOf<String>()
    var rest = text.trim()
    while (rest.length > max) {
        var cut = rest.take(max).lastIndexOfAny(charArrayOf('.', '!', '?', '।', '\n'))
        if (cut < max / 3) cut = rest.take(max).lastIndexOf(' ')
        if (cut <= 0) cut = max - 1
        out += rest.take(cut + 1).trim()
        rest = rest.drop(cut + 1).trim()
    }
    if (rest.isNotEmpty()) out += rest
    return out
}

fun isBengali(s: String): Boolean {
    val letters = s.count { it.isLetter() || it in '\u0980'..'\u09FF' }
    return letters > 0 && s.count { it in '\u0980'..'\u09FF' } * 3 > letters
}

// Splits mixed text into Bengali and English runs; numbers and symbols stay with the current run.
fun segments(text: String): List<String> {
    val out = mutableListOf<String>()
    val run = StringBuilder()
    var bengali: Boolean? = null
    for (word in text.split(Regex("(?<=\\s)"))) {
        val b = when {
            word.any { it in '\u0980'..'\u09FF' } -> true
            word.any { it in 'a'..'z' || it in 'A'..'Z' } -> false
            else -> null
        }
        if (b != null && bengali != null && b != bengali) { out += run.toString().trim(); run.clear() }
        if (b != null) bengali = b
        run.append(word)
    }
    if (run.isNotBlank()) out += run.toString().trim()
    return out
}
