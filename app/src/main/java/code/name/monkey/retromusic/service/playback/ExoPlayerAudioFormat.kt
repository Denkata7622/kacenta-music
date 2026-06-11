package code.name.monkey.retromusic.service.playback

import com.google.android.exoplayer2.C
import com.google.android.exoplayer2.ExoPlayer
import com.google.android.exoplayer2.Format

internal fun ExoPlayer.selectedAudioFormat(): PlaybackAudioFormat? {
    val format = currentTracks.groups.asSequence()
        .filter { it.type == C.TRACK_TYPE_AUDIO }
        .flatMap { group ->
            (0 until group.length).asSequence()
                .filter(group::isTrackSelected)
                .map(group::getTrackFormat)
        }
        .firstOrNull()
        ?: return null
    return PlaybackAudioFormat(
        sampleRate = format.sampleRate.takeIf { it != Format.NO_VALUE },
        bitDepth = bitDepth(format.pcmEncoding),
        codec = codecName(format.sampleMimeType, format.codecs),
    )
}

private fun bitDepth(pcmEncoding: Int): Int? = when (pcmEncoding) {
    C.ENCODING_PCM_8BIT -> 8
    C.ENCODING_PCM_16BIT -> 16
    C.ENCODING_PCM_24BIT -> 24
    C.ENCODING_PCM_32BIT, C.ENCODING_PCM_FLOAT -> 32
    else -> null
}

private fun codecName(mimeType: String?, codecs: String?): String? {
    return when (mimeType) {
        "audio/mpeg" -> "MP3"
        "audio/flac" -> "FLAC"
        "audio/aac", "audio/mp4a-latm" -> "AAC"
        "audio/opus" -> "OPUS"
        "audio/vorbis" -> "VORBIS"
        "audio/ac3" -> "AC-3"
        "audio/eac3", "audio/eac3-joc" -> "E-AC-3"
        "audio/raw", "audio/wav", "audio/x-wav" -> "PCM"
        null -> codecs?.uppercase()
        else -> mimeType.substringAfter('/').removePrefix("x-").uppercase()
    }
}
