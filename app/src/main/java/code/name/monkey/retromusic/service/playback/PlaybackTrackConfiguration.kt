package code.name.monkey.retromusic.service.playback

data class PlaybackTrackConfiguration(
    val replayGainEnabled: Boolean = false,
    val replayGainDb: Float = 0f,
    val truePeakDb: Float? = null,
    val bitPerfect: Boolean = false,
    val sampleRate: Int? = null,
    val channelCount: Int? = null,
) {
    companion object {
        val Default = PlaybackTrackConfiguration()
    }
}
