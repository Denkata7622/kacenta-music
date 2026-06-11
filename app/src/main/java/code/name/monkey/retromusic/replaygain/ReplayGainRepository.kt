package code.name.monkey.retromusic.replaygain

import code.name.monkey.retromusic.model.Song
import kotlinx.coroutines.flow.Flow

interface ReplayGainRepository {
    suspend fun get(song: Song): ReplayGainEntity?
    fun observe(songId: Long): Flow<ReplayGainEntity?>
    suspend fun markPending(song: Song)
    suspend fun saveSuccess(song: Song, integratedLufs: Float, truePeakDb: Float, gainDb: Float)
    suspend fun saveFailure(song: Song, reason: String)
    suspend fun invalidate(songId: Long)
}

class RealReplayGainRepository(private val dao: ReplayGainDao) : ReplayGainRepository {
    override suspend fun get(song: Song): ReplayGainEntity? =
        dao.get(song.id)?.takeIf { it.path == song.data && it.songModifiedAt == song.dateModified }

    override fun observe(songId: Long): Flow<ReplayGainEntity?> = dao.observe(songId)

    override suspend fun markPending(song: Song) {
        dao.upsert(baseEntity(song).copy(status = ReplayGainEntity.STATUS_PENDING))
    }

    override suspend fun saveSuccess(song: Song, integratedLufs: Float, truePeakDb: Float, gainDb: Float) {
        dao.upsert(
            baseEntity(song).copy(
                integratedLufs = integratedLufs,
                truePeakDb = truePeakDb,
                gainDb = gainDb,
                status = ReplayGainEntity.STATUS_SUCCESS,
            )
        )
    }

    override suspend fun saveFailure(song: Song, reason: String) {
        dao.upsert(baseEntity(song).copy(status = ReplayGainEntity.STATUS_FAILED, failureReason = reason))
    }

    override suspend fun invalidate(songId: Long) = dao.delete(songId)

    private fun baseEntity(song: Song) = ReplayGainEntity(
        songId = song.id,
        path = song.data,
        songModifiedAt = song.dateModified,
        integratedLufs = null,
        truePeakDb = null,
        gainDb = null,
        status = ReplayGainEntity.STATUS_PENDING,
        analyzedAt = System.currentTimeMillis(),
        failureReason = null,
    )
}
