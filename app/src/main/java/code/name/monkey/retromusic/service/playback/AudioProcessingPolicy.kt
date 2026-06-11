package code.name.monkey.retromusic.service.playback

data class EffectiveAudioProcessing(
    val bitPerfect: Boolean,
    val replayGain: Boolean,
    val crossFadeDuration: Int,
    val audioFadeDuration: Int,
    val speed: Float,
    val pitch: Float,
    val allowDucking: Boolean,
    val allowAudioEffects: Boolean,
)

class AudioProcessingPolicy {
    fun resolve(
        bitPerfectRequested: Boolean,
        bitPerfectAvailable: Boolean,
        replayGainRequested: Boolean,
        crossFadeDuration: Int,
        audioFadeDuration: Int,
        speed: Float,
        pitch: Float,
    ): EffectiveAudioProcessing {
        val bitPerfect = bitPerfectRequested && bitPerfectAvailable
        return EffectiveAudioProcessing(
            bitPerfect = bitPerfect,
            replayGain = replayGainRequested && !bitPerfect,
            crossFadeDuration = if (bitPerfect) 0 else crossFadeDuration,
            audioFadeDuration = if (bitPerfect) 0 else audioFadeDuration,
            speed = if (bitPerfect) 1f else speed,
            pitch = if (bitPerfect) 1f else pitch,
            allowDucking = !bitPerfect,
            allowAudioEffects = !bitPerfect,
        )
    }
}
