package com.smp.droidready.data.device

/** Splits [text] into pieces of at most [limit] characters, at a sentence or word if it can. */
fun splitForSpeech(text: String, limit: Int): List<String> {
    val pieces = mutableListOf<String>()
    var rest = text.trim()
    while (rest.length > limit) {
        val head = rest.take(limit + 1)
        val sentence = head.lastIndexOf(". ", limit - 1)
        val cut = when {
            sentence > 0 -> sentence + 1
            head.lastIndexOf(' ') > 0 -> head.lastIndexOf(' ')
            else -> limit
        }
        pieces += rest.take(cut).trim()
        rest = rest.substring(cut).trim()
    }
    if (rest.isNotEmpty()) pieces += rest
    return pieces
}
