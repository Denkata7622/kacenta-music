package code.name.monkey.retromusic.audio.bitperfect

import android.content.Context
import android.media.MediaExtractor
import android.media.MediaFormat
import code.name.monkey.retromusic.model.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class NativeAudioFormat(val sampleRate: Int, val channelCount: Int)

class NativeAudioFormatResolver(private val context: Context) {
    suspend fun resolve(song: Song): NativeAudioFormat? = withContext(Dispatchers.IO) {
        val extractor = MediaExtractor()
        try {
            extractor.setDataSource(context, songUri(song), null)
            (0 until extractor.trackCount)
                .asSequence()
                .map { extractor.getTrackFormat(it) }
                .firstOrNull { it.getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true }
                ?.let {
                    NativeAudioFormat(
                        sampleRate = it.getInteger(MediaFormat.KEY_SAMPLE_RATE),
                        channelCount = it.getInteger(MediaFormat.KEY_CHANNEL_COUNT),
                    )
                }
        } catch (_: Exception) {
            null
        } finally {
            extractor.release()
        }
    }

    private fun songUri(song: Song) =
        if (song.data.startsWith("content://")) android.net.Uri.parse(song.data)
        else android.net.Uri.fromFile(java.io.File(song.data))
}
