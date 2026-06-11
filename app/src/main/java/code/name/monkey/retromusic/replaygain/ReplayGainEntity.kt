package code.name.monkey.retromusic.replaygain

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity
data class ReplayGainEntity(
    @PrimaryKey val songId: Long,
    val path: String,
    val songModifiedAt: Long,
    val integratedLufs: Float?,
    val truePeakDb: Float?,
    val gainDb: Float?,
    val status: String,
    val analyzedAt: Long,
    val failureReason: String?,
) {
    companion object {
        const val STATUS_PENDING = "pending"
        const val STATUS_SUCCESS = "success"
        const val STATUS_FAILED = "failed"
    }
}
