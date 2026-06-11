package code.name.monkey.retromusic.service.playback

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioProcessingPolicyTest {
    private val policy = AudioProcessingPolicy()

    @Test
    fun bitPerfectTakesPrecedenceOverAllProcessing() {
        val result = policy.resolve(true, true, true, 8, 500, 1.25f, 0.9f)
        assertTrue(result.bitPerfect)
        assertFalse(result.replayGain)
        assertEquals(0, result.crossFadeDuration)
        assertEquals(0, result.audioFadeDuration)
        assertEquals(1f, result.speed)
        assertEquals(1f, result.pitch)
        assertFalse(result.allowDucking)
        assertFalse(result.allowAudioEffects)
    }

    @Test
    fun unavailableBitPerfectPreservesSavedProcessing() {
        val result = policy.resolve(true, false, true, 4, 300, 1.1f, 1f)
        assertFalse(result.bitPerfect)
        assertTrue(result.replayGain)
        assertEquals(4, result.crossFadeDuration)
        assertEquals(300, result.audioFadeDuration)
    }
}
