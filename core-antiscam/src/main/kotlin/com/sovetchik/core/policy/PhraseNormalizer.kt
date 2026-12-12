package com.sovetchik.core.policy

object PhraseNormalizer {
    private val endings = listOf("ется","ами","ого","ать","ий","ый","ой","ая","ые","ов","ев","ии","ия","ем","ом","у","ю","а","я","ы","и","е","о")

    fun normalize(text: String): String =
        text.lowercase()
            .replace('ё', 'е')
            .map { if (it.isLetterOrDigit()) it else ' ' }
            .joinToString("")
            .trim()
            .split(' ')
            .filter { it.isNotEmpty() }
            .joinToString(" ")

    fun tokens(text: String): List<String> =
        normalize(text).split(' ').filter { it.isNotEmpty() }

    fun stemRu(word: String): String {
        val w = normalize(word)
        if (w.length < 4 || w.any { it in 'a'..'z' }) return w
        for (end in endings) {
            if (w.endsWith(end) && w.length - end.length >= 3) return w.dropLast(end.length)
        }
        return w
    }
}

fun normalize(text: String): String = PhraseNormalizer.normalize(text)
fun tokens(text: String): List<String> = PhraseNormalizer.tokens(text)
fun stemRu(word: String): String = PhraseNormalizer.stemRu(word)
