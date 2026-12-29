package com.sovetchik.platform.audio

sealed class WhisperEngineState {
    data object NotInstalled : WhisperEngineState()
    data object Loading : WhisperEngineState()
    data object Ready : WhisperEngineState()
    data class Unavailable(val reason: String) : WhisperEngineState()
}
