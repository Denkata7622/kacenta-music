package code.name.monkey.retromusic.service.playback

import com.google.android.exoplayer2.PlaybackException

object DecoderFallbackPolicy {
    fun isEmulator(fingerprint: String): Boolean {
        val normalized = fingerprint.lowercase()
        return normalized.contains("generic") || normalized.contains("vbox")
    }

    fun isDecoderError(error: PlaybackException): Boolean = isDecoderErrorCode(error.errorCode)

    fun isDecoderErrorCode(errorCode: Int): Boolean = when (errorCode) {
        PlaybackException.ERROR_CODE_DECODER_INIT_FAILED,
        PlaybackException.ERROR_CODE_DECODER_QUERY_FAILED,
        PlaybackException.ERROR_CODE_DECODING_FAILED,
        PlaybackException.ERROR_CODE_DECODING_FORMAT_EXCEEDS_CAPABILITIES,
        PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED -> true
        else -> false
    }
}
