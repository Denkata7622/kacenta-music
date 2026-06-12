package com.denkata7622.kacenta.music.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface LyricsDao {
    @Query("SELECT * FROM LyricsEntity WHERE songId = :songId LIMIT 1")
    suspend fun lyricsWithSongId(songId: Long): LyricsEntity?

    @Query("SELECT * FROM LyricsEntity WHERE songId = :songId LIMIT 1")
    fun observeLyrics(songId: Long): Flow<LyricsEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(lyricsEntity: LyricsEntity)

    @Query("DELETE FROM LyricsEntity WHERE songId = :songId")
    suspend fun delete(songId: Long)
}
