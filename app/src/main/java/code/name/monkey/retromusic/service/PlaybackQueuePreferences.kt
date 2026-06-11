package code.name.monkey.retromusic.service

import android.content.Context
import androidx.preference.PreferenceManager
import code.name.monkey.retromusic.extensions.uri
import code.name.monkey.retromusic.model.Song
import code.name.monkey.retromusic.repository.SongRepository
import com.google.gson.Gson
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class PlaybackQueuePreferences(
    context: Context,
    private val songRepository: SongRepository,
) {
    private val contentResolver = context.applicationContext.contentResolver
    private val preferences = PreferenceManager.getDefaultSharedPreferences(context.applicationContext)
    private val gson = Gson()
    private val mutex = Mutex()

    suspend fun save(
        playingQueue: List<Song>,
        originalPlayingQueue: List<Song>,
        currentIndex: Int,
    ) = withContext(IO) {
        val snapshot = QueueSnapshot(
            playingSongIds = playingQueue.map(Song::id),
            originalSongIds = originalPlayingQueue.map(Song::id),
            currentIndex = currentIndex,
            currentSongId = playingQueue.getOrNull(currentIndex)?.id,
        )
        mutex.withLock {
            preferences.edit().putString(PREF_QUEUE_JSON, gson.toJson(snapshot)).commit()
        }
    }

    suspend fun restore(): RestoredQueue? = withContext(IO) {
        val json = mutex.withLock { preferences.getString(PREF_QUEUE_JSON, null) } ?: return@withContext null
        val snapshot = runCatching { gson.fromJson(json, QueueSnapshot::class.java) }.getOrNull()
            ?: return@withContext null
        val playingQueue = resolveAvailableSongs(snapshot.playingSongIds)
        if (playingQueue.isEmpty()) return@withContext null

        val originalQueue = resolveAvailableSongs(snapshot.originalSongIds)
            .takeIf { it.size == playingQueue.size }
            ?: playingQueue
        val currentIndex = snapshot.currentSongId
            ?.let { currentSongId -> playingQueue.indexOfFirst { it.id == currentSongId } }
            ?.takeIf { it >= 0 }
            ?: snapshot.currentIndex.coerceIn(playingQueue.indices)

        RestoredQueue(playingQueue, originalQueue, currentIndex)
    }

    private fun resolveAvailableSongs(songIds: List<Long>): List<Song> {
        return songIds.mapNotNull { songId ->
            songRepository.song(songId).takeIf(::isAvailable)
        }
    }

    private fun isAvailable(song: Song): Boolean {
        if (song.id == Song.emptySong.id) return false
        return runCatching {
            contentResolver.openAssetFileDescriptor(song.uri, "r")?.use { true } == true
        }.getOrDefault(false)
    }

    data class RestoredQueue(
        val playingQueue: List<Song>,
        val originalPlayingQueue: List<Song>,
        val currentIndex: Int,
    )

    private data class QueueSnapshot(
        val playingSongIds: List<Long> = emptyList(),
        val originalSongIds: List<Long> = emptyList(),
        val currentIndex: Int = -1,
        val currentSongId: Long? = null,
    )

    private companion object {
        const val PREF_QUEUE_JSON = "playback_queue_json"
    }
}
