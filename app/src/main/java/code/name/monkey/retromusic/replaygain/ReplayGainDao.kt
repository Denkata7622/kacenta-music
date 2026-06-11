package code.name.monkey.retromusic.replaygain

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ReplayGainDao {
    @Query("SELECT * FROM ReplayGainEntity WHERE songId = :songId LIMIT 1")
    suspend fun get(songId: Long): ReplayGainEntity?

    @Query("SELECT * FROM ReplayGainEntity WHERE songId = :songId LIMIT 1")
    fun observe(songId: Long): Flow<ReplayGainEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: ReplayGainEntity)

    @Query("DELETE FROM ReplayGainEntity WHERE songId = :songId")
    suspend fun delete(songId: Long)
}
