package code.name.monkey.retromusic.replaygain

import android.content.Context
import android.os.Build
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import code.name.monkey.retromusic.model.Song

class ReplayGainScheduler(context: Context) {
    private val workManager = WorkManager.getInstance(context)

    fun enqueue(song: Song) {
        val request = OneTimeWorkRequestBuilder<ReplayGainAnalyzeWorker>()
            .setInputData(song.toInputData())
            .setConstraints(TRACK_CONSTRAINTS)
            .addTag(TAG_ANALYSIS)
            .build()
        workManager.enqueueUniqueWork("$TAG_TRACK-${song.id}", ExistingWorkPolicy.KEEP, request)
    }

    fun enqueueLibrary(songs: List<Song>) {
        val requests = songs.map { song ->
            OneTimeWorkRequestBuilder<ReplayGainAnalyzeWorker>()
                .setInputData(song.toInputData())
                .setConstraints(LIBRARY_CONSTRAINTS)
                .addTag(TAG_ANALYSIS)
                .addTag(TAG_LIBRARY)
                .build()
        }
        if (requests.isEmpty()) return
        var continuation = workManager.beginUniqueWork(
            TAG_LIBRARY,
            ExistingWorkPolicy.REPLACE,
            requests.first(),
        )
        requests.drop(1).forEach { request ->
            continuation = continuation.then(request)
        }
        continuation.enqueue()
    }

    fun cancelAll() = workManager.cancelAllWorkByTag(TAG_ANALYSIS)

    private fun Song.toInputData() = workDataOf(
        ReplayGainAnalyzeWorker.KEY_SONG_ID to id,
        ReplayGainAnalyzeWorker.KEY_PATH to data,
        ReplayGainAnalyzeWorker.KEY_DATE_MODIFIED to dateModified,
        ReplayGainAnalyzeWorker.KEY_TITLE to title,
        ReplayGainAnalyzeWorker.KEY_ARTIST to artistName,
        ReplayGainAnalyzeWorker.KEY_ALBUM to albumName,
    )

    companion object {
        const val TAG_ANALYSIS = "replay-gain-analysis"
        const val TAG_LIBRARY = "replay-gain-library-analysis"
        private const val TAG_TRACK = "replay-gain-track"
        private val TRACK_CONSTRAINTS = constraints(requireUnmeteredNetwork = true)
        private val LIBRARY_CONSTRAINTS = constraints(requireCharging = true)

        private fun constraints(
            requireUnmeteredNetwork: Boolean = false,
            requireCharging: Boolean = false,
        ): Constraints = Constraints.Builder()
            .apply {
                if (requireUnmeteredNetwork) setRequiredNetworkType(NetworkType.UNMETERED)
                if (requireCharging) setRequiresCharging(true)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) setRequiresDeviceIdle(true)
            }
            .build()
    }
}
