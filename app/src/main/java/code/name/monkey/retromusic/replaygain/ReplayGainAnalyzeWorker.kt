package code.name.monkey.retromusic.replaygain

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import code.name.monkey.retromusic.model.Song
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

class ReplayGainAnalyzeWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params), KoinComponent {
    private val repository: ReplayGainRepository by inject()
    private val analyzer: FfmpegReplayGainAnalyzer by inject()

    override suspend fun doWork(): Result {
        val song = inputData.toSong() ?: return Result.failure()
        val cached = repository.get(song)
        if (cached?.status == ReplayGainEntity.STATUS_SUCCESS) return Result.success()

        repository.markPending(song)
        setProgress(workDataOf(KEY_PROGRESS to 10))
        return when (val result = analyzer.analyze(song.data)) {
            is ReplayGainAnalysisResult.Success -> {
                repository.saveSuccess(
                    song,
                    result.analysis.integratedLufs,
                    result.analysis.truePeakDb,
                    result.analysis.gainDb,
                )
                setProgress(workDataOf(KEY_PROGRESS to 100))
                Result.success()
            }
            is ReplayGainAnalysisResult.Failure -> {
                if (result.transient && runAttemptCount < 3) {
                    Result.retry()
                } else {
                    repository.saveFailure(song, result.reason)
                    Result.failure(workDataOf(KEY_FAILURE_REASON to result.reason))
                }
            }
        }
    }

    companion object {
        const val KEY_PROGRESS = "progress"
        const val KEY_FAILURE_REASON = "failure_reason"
        const val KEY_SONG_ID = "song_id"
        const val KEY_PATH = "path"
        const val KEY_DATE_MODIFIED = "date_modified"
        const val KEY_TITLE = "title"
        const val KEY_ARTIST = "artist"
        const val KEY_ALBUM = "album"

        private fun androidx.work.Data.toSong(): Song? {
            val path = getString(KEY_PATH) ?: return null
            return Song(
                id = getLong(KEY_SONG_ID, -1),
                title = getString(KEY_TITLE).orEmpty(),
                trackNumber = 0,
                year = 0,
                duration = 0,
                data = path,
                dateModified = getLong(KEY_DATE_MODIFIED, -1),
                albumId = -1,
                albumName = getString(KEY_ALBUM).orEmpty(),
                artistId = -1,
                artistName = getString(KEY_ARTIST).orEmpty(),
                composer = null,
                albumArtist = null,
            )
        }
    }
}
