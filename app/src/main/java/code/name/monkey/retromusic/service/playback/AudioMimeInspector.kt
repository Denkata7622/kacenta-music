package code.name.monkey.retromusic.service.playback

import android.media.MediaExtractor
import android.media.MediaFormat
import code.name.monkey.retromusic.model.Song
import com.google.android.exoplayer2.util.MimeTypes
import timber.log.Timber

internal data class AudioMimeInspection(
    val mimeType: String?,
    val isMislabeledFlac: Boolean,
) {
    val isSeekable: Boolean
        get() = !isMislabeledFlac
}

internal fun inspectAudioMime(song: Song): AudioMimeInspection {
    if (!song.data.endsWith(".flac", ignoreCase = true)) {
        return AudioMimeInspection(mimeType = null, isMislabeledFlac = false)
    }
    val mimeType = readActualAudioMime(song.data)
    val isMislabeledFlac = mimeType != null && mimeType != MimeTypes.AUDIO_FLAC
    if (isMislabeledFlac) {
        Timber.w(
            "File extension is FLAC but audio MIME is %s: %s",
            mimeType,
            song.data
        )
    }
    return AudioMimeInspection(mimeType = mimeType, isMislabeledFlac = isMislabeledFlac)
}

private fun readActualAudioMime(path: String): String? {
    val extractor = MediaExtractor()
    return try {
        extractor.setDataSource(path)
        for (trackIndex in 0 until extractor.trackCount) {
            val format = extractor.getTrackFormat(trackIndex)
            val mimeType = format.getString(MediaFormat.KEY_MIME)
            if (mimeType?.startsWith("audio/") == true) {
                return mimeType
            }
        }
        null
    } catch (error: Throwable) {
        Timber.d(error, "Unable to inspect audio MIME for %s", path)
        null
    } finally {
        extractor.release()
    }
}
