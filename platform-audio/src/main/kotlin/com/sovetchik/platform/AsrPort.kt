package com.sovetchik.platform

interface AsrPort {
    fun start(onPartial: (String) -> Unit): Boolean
    fun feed(pcm: ShortArray)
    fun stop()
}
