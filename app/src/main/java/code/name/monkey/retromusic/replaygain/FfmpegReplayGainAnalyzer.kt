package code.name.monkey.retromusic.replaygain

import android.content.Context
import android.os.Build
import androidx.core.net.toUri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

sealed class ReplayGainAnalysisResult {
    data class Success(val analysis: LoudnessAnalysis) : ReplayGainAnalysisResult()
    data class Failure(val reason: String, val transient: Boolean = false) : ReplayGainAnalysisResult()
}

class FfmpegReplayGainAnalyzer(
    private val context: Context,
    private val parser: LoudnormOutputParser,
) {
    suspend fun analyze(path: String): ReplayGainAnalysisResult = withContext(Dispatchers.IO) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) {
            return@withContext ReplayGainAnalysisResult.Failure("ReplayGain analysis requires Android 6.0 or newer")
        }
        runCatching {
            val ffmpegKit = Class.forName("com.arthenica.ffmpegkit.FFmpegKit")
            val inputUri = path.toUri()
            val descriptor = if (inputUri.scheme == "content") {
                context.contentResolver.openFileDescriptor(inputUri, "r")
            } else null
            descriptor.use {
                val input = it?.let { pfd -> "/proc/self/fd/${pfd.fd}" } ?: path
                val command = "-hide_banner -t 30 -i ${quote(input)} -af loudnorm=I=-16:LRA=11:TP=-1.5:print_format=json -f null -"
                val session = ffmpegKit.getMethod("execute", String::class.java).invoke(null, command)
                val output = session.javaClass.getMethod("getAllLogsAsString").invoke(session) as String
                parser.parse(output)?.let(ReplayGainAnalysisResult::Success)
                    ?: ReplayGainAnalysisResult.Failure("ffmpeg loudnorm output did not contain valid JSON")
            }
        }.getOrElse {
            val unavailable = it is ClassNotFoundException
            ReplayGainAnalysisResult.Failure(
                reason = if (unavailable) "ffmpeg-kit backend is not installed" else (it.message ?: it.javaClass.simpleName),
                transient = !unavailable,
            )
        }
    }

    private fun quote(value: String): String = "'${value.replace("'", "'\\''")}'"
}
