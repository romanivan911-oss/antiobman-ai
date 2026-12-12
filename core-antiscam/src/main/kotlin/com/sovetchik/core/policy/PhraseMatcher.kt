package com.sovetchik.core.policy

/**
 * Проверяет, содержатся ли все слова из фразы подряд в окне с сохранением порядка,
 * при этом пропуская служебные слова.
 */
fun matchPhrase(window: List<String>, phrase: String): Boolean {
    val words = phrase.split("\\s+".toRegex()).filter { it.isNotEmpty() }
    
    if (words.isEmpty()) return true
    
    // Служебные слова, которые можно пропускать
    val serviceWords = setOf("из", "с", "на", "в")
    
    val filteredWords = words.filter { word ->
        !serviceWords.contains(word.lowercase())
    }
    
    if (filteredWords.isEmpty()) return true
    
    // Ищем последовательность слов в окне
    outer@ for (i in window.indices) {
        if (i + filteredWords.size > window.size) break
        
        var wordIndex = 0
        var windowIndex = i
        
        while (wordIndex < filteredWords.size) {
            // Пропускаем служебные слова в окне
            while (windowIndex < window.size && serviceWords.contains(window[windowIndex].lowercase())) {
                windowIndex++
            }
            
            if (windowIndex >= window.size) break
            
            val windowWord = window[windowIndex].lowercase()
            val phraseWord = filteredWords[wordIndex].lowercase()
            
            if (windowWord == phraseWord) {
                wordIndex++
                windowIndex++
            } else {
                continue@outer
            }
        }
        
        return true
    }
    
    return false
}
