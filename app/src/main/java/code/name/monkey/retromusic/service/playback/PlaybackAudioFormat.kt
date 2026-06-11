package code.name.monkey.retromusic.service.playback

import java.util.Locale

data class PlaybackAudioFormat(
    val sampleRate: Int?,
    val bitDepth: Int?,
    val codec: String?,
) {
    val displayText: String
        get() = listOf(
            sampleRate?.let(::formatSampleRate) ?: UNKNOWN,
            bitDepth?.let { "$it bit" } ?: UNKNOWN,
            codec ?: UNKNOWN,
        ).joinToString(" \u2022 ")

    private fun formatSampleRate(sampleRate: Int): String {
        val kilohertz = sampleRate / 1_000.0
        val value = if (sampleRate % 1_000 == 0) {
            sampleRate.div(1_000).toString()
        } else {
            String.format(Locale.US, "%.1f", kilohertz)
        }
        return "$value kHz"
    }

    private companion object {
        const val UNKNOWN = "Unknown"
    }
}
