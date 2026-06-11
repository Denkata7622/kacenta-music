package code.name.monkey.retromusic.replaygain

import com.google.android.exoplayer2.C
import com.google.android.exoplayer2.audio.AudioProcessor
import org.junit.Assert.assertEquals
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

class ReplayGainAudioProcessorTest {
    @Test
    fun disabledProcessorPassesPcm16Through() {
        val output = process16(shortArrayOf(-1000, 0, 1000), enabled = false, gainDb = 12f)
        assertEquals(listOf<Short>(-1000, 0, 1000), output.toList())
    }

    @Test
    fun attenuationIsApplied() {
        val output = process16(shortArrayOf(1000), gainDb = -6f)
        assertEquals(501, output.single().toInt())
    }

    @Test
    fun positiveGainIsClampedToUnity() {
        val output = process16(shortArrayOf(1000), gainDb = 6f)
        assertEquals(1000, output.single().toInt())
    }

    @Test
    fun negativeTruePeakDoesNotAllowPositiveGain() {
        val output = process16(shortArrayOf(1000), gainDb = 12f, truePeakDb = -3f)
        assertEquals(1000, output.single().toInt())
    }

    @Test
    fun truePeakLimitsUnityGain() {
        val output = process16(shortArrayOf(1000), gainDb = 0f, truePeakDb = 3f)
        assertEquals(708, output.single().toInt())
    }

    @Test
    fun positiveGainCannotClipPcm16() {
        val output = process16(shortArrayOf(30000), gainDb = 6f)
        assertEquals(30000, output.single().toInt())
    }

    @Test
    fun bitPerfectModePassesThrough() {
        val output = process16(shortArrayOf(1234), enabled = true, bitPerfect = true, gainDb = -12f)
        assertEquals(1234, output.single().toInt())
    }

    private fun process16(
        samples: ShortArray,
        enabled: Boolean = true,
        bitPerfect: Boolean = false,
        gainDb: Float,
        truePeakDb: Float? = null,
    ): ShortArray {
        val processor = ReplayGainAudioProcessor()
        processor.setGain(enabled, bitPerfect, gainDb, truePeakDb)
        processor.configure(AudioProcessor.AudioFormat(44_100, 2, C.ENCODING_PCM_16BIT))
        processor.flush()
        val input = ByteBuffer.allocateDirect(samples.size * 2).order(ByteOrder.LITTLE_ENDIAN)
        samples.forEach(input::putShort)
        input.flip()
        processor.queueInput(input)
        val output = processor.output.order(ByteOrder.LITTLE_ENDIAN)
        return ShortArray(output.remaining() / 2) { output.short }
    }
}
