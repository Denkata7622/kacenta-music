package code.name.monkey.retromusic.replaygain

import com.google.gson.JsonParser

data class LoudnessAnalysis(val integratedLufs: Float, val truePeakDb: Float, val gainDb: Float)

class LoudnormOutputParser {
    fun parse(output: String): LoudnessAnalysis? {
        val start = output.lastIndexOf('{')
        val end = output.indexOf('}', start)
        if (start < 0 || end <= start) return null
        return runCatching {
            @Suppress("DEPRECATION")
            val json = JsonParser().parse(output.substring(start, end + 1)).asJsonObject
            val integrated: Float = json.get("input_i").asString.toFloat()
            val truePeak: Float = json.get("input_tp").asString.toFloat()
            LoudnessAnalysis(integrated, truePeak, TARGET_LUFS - integrated)
        }.getOrNull()
    }

    companion object {
        const val TARGET_LUFS = -16f
    }
}
