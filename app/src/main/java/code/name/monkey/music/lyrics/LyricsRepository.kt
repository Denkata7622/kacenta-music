package code.name.monkey.music.lyrics

import code.name.monkey.retromusic.db.LyricsDao
import code.name.monkey.retromusic.db.LyricsEntity
import code.name.monkey.retromusic.model.Song
import code.name.monkey.music.model.lyrics.AbsSynchronizedLyrics
import code.name.monkey.retromusic.util.LyricUtil
import code.name.monkey.retromusic.util.MusicUtil
import code.name.monkey.retromusic.util.PreferenceUtil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File

interface LyricsRemoteDataSource {
    suspend fun find(song: Song): RemoteLyrics?
}

data class RemoteLyrics(val content: String, val synchronized: Boolean, val source: String)

object NoOpLyricsRemoteDataSource : LyricsRemoteDataSource {
    override suspend fun find(song: Song): RemoteLyrics? = null
}

interface LyricsRepository {
    suspend fun resolve(song: Song, forceRefresh: Boolean = false): LyricsEntity?
    fun observe(songId: Long): Flow<LyricsEntity?>
    suspend fun saveEdited(song: Song, content: String, synchronized: Boolean)
}

class RealLyricsRepository(
    private val dao: LyricsDao,
    private val remote: LyricsRemoteDataSource,
    private val localLrcFinder: LocalLrcFinder,
) : LyricsRepository {
    override suspend fun resolve(song: Song, forceRefresh: Boolean): LyricsEntity? = withContext(Dispatchers.IO) {
        if (PreferenceUtil.isLocalLrcEnabled) {
            localLrcFinder.find(song.data)
                ?.let { runCatching(it::readText).getOrNull() }
                ?.takeIf(String::isNotBlank)
                ?.let { return@withContext cache(song, it, "local_lrc") }
        }

        val cached = if (!forceRefresh) {
            dao.lyricsWithSongId(song.id)
                ?.takeIf { it.songModifiedAt == song.dateModified }
        } else {
            null
        }
        cached?.takeIf { it.source == "edited" }?.let { return@withContext it }

        LyricUtil.getEmbeddedSyncedLyrics(song.data)?.let {
            return@withContext cache(song, it, "embedded")
        }
        MusicUtil.getLyrics(song)?.takeIf { it.isNotBlank() && it != "No lyrics found" }?.let {
            return@withContext cache(song, it, "embedded")
        }
        if (!forceRefresh && PreferenceUtil.isLyricsCacheEnabled) {
            cached?.let { return@withContext it }
        }
        remote.find(song)?.takeIf { it.content.isNotBlank() }?.let {
            return@withContext cache(song, it.content, it.source, it.synchronized)
        }
        null
    }

    override fun observe(songId: Long): Flow<LyricsEntity?> = dao.observeLyrics(songId)

    override suspend fun saveEdited(song: Song, content: String, synchronized: Boolean) {
        cache(song, content, "edited", synchronized)
    }

    private suspend fun cache(
        song: Song,
        content: String,
        source: String,
        synchronized: Boolean = code.name.monkey.music.model.lyrics.AbsSynchronizedLyrics.isSynchronized(content),
    ): LyricsEntity {
        val entity = LyricsEntity(
            songId = song.id,
            title = song.title,
            artist = song.artistName,
            album = song.albumName,
            content = content,
            source = source,
            synchronized = synchronized,
            songModifiedAt = song.dateModified,
            updatedAt = System.currentTimeMillis(),
        )
        if (PreferenceUtil.isLyricsCacheEnabled || source == "edited" || source == "embedded") {
            dao.upsert(entity)
        }
        return entity
    }

}
