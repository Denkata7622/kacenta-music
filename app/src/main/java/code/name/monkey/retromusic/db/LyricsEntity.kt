package code.name.monkey.retromusic.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity
data class LyricsEntity(
    @PrimaryKey val songId: Long,
    val title: String,
    val artist: String,
    val album: String,
    val content: String,
    val source: String,
    val synchronized: Boolean,
    val songModifiedAt: Long,
    val updatedAt: Long,
)
