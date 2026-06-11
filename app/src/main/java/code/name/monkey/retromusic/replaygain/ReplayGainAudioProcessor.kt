package code.name.monkey.retromusic.replaygain

import com.google.android.exoplayer2.C
import com.google.android.exoplayer2.audio.AudioProcessor
import com.google.android.exoplayer2.audio.BaseAudioProcessor
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

class ReplayGainAudioProcessor : BaseAudioProcessor() {
    data class GainState(
        val enabled: Boolean = false,
        val bitPerfect: Boolean = false,
        val gainDb: Float = 0f,
        val truePeakDb: Float? = null,
    ) {
        val multiplier: Float
            get() {
                if (!enabled || bitPerfect) return 1f
                val gain = 10.0.pow(min(gainDb, 0f) / 20.0).toFloat()
                val peakLimit = truePeakDb?.let { 1f / 10.0.pow(it / 20.0).toFloat() } ?: Float.MAX_VALUE
                return min(gain, peakLimit)
            }
    }

    private val state = AtomicReference(GainState())

    fun setGain(enabled: Boolean, bitPerfect: Boolean, gainDb: Float, truePeakDb: Float?) {
        state.set(GainState(enabled, bitPerfect, gainDb, truePeakDb))
    }

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        return when (inputAudioFormat.encoding) {
            C.ENCODING_PCM_16BIT,
            C.ENCODING_PCM_24BIT,
            C.ENCODING_PCM_32BIT,
            C.ENCODING_PCM_FLOAT -> inputAudioFormat
            else -> throw AudioProcessor.UnhandledAudioFormatException(inputAudioFormat)
        }
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val size = inputBuffer.remaining()
        if (size == 0) return
        val output = replaceOutputBuffer(size).order(ByteOrder.LITTLE_ENDIAN)
        val multiplier = state.get().multiplier
        if (multiplier == 1f) {
            output.put(inputBuffer)
            output.flip()
            return
        }

        when (inputAudioFormat.encoding) {
            C.ENCODING_PCM_16BIT -> process16Bit(inputBuffer, output, multiplier)
            C.ENCODING_PCM_24BIT -> process24Bit(inputBuffer, output, multiplier)
            C.ENCODING_PCM_32BIT -> process32Bit(inputBuffer, output, multiplier)
            C.ENCODING_PCM_FLOAT -> processFloat(inputBuffer, output, multiplier)
        }
        output.flip()
    }

    private fun process16Bit(input: ByteBuffer, output: ByteBuffer, multiplier: Float) {
        input.order(ByteOrder.LITTLE_ENDIAN)
        while (input.remaining() >= 2) {
            val sample = (input.short * multiplier).roundToInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            output.putShort(sample.toShort())
        }
    }

    private fun process24Bit(input: ByteBuffer, output: ByteBuffer, multiplier: Float) {
        while (input.remaining() >= 3) {
            val b0 = input.get().toInt() and 0xff
            val b1 = input.get().toInt() and 0xff
            val b2 = input.get().toInt()
            val sample = (b0 or (b1 shl 8) or (b2 shl 16))
            val adjusted = (sample * multiplier).roundToInt().coerceIn(-8_388_608, 8_388_607)
            output.put((adjusted and 0xff).toByte())
            output.put((adjusted shr 8 and 0xff).toByte())
            output.put((adjusted shr 16 and 0xff).toByte())
        }
    }

    private fun process32Bit(input: ByteBuffer, output: ByteBuffer, multiplier: Float) {
        input.order(ByteOrder.LITTLE_ENDIAN)
        while (input.remaining() >= 4) {
            val sample = input.int
            val adjusted = (sample.toDouble() * multiplier)
                .coerceIn(Int.MIN_VALUE.toDouble(), Int.MAX_VALUE.toDouble())
                .toLong()
            output.putInt(adjusted.toInt())
        }
    }

    private fun processFloat(input: ByteBuffer, output: ByteBuffer, multiplier: Float) {
        input.order(ByteOrder.LITTLE_ENDIAN)
        while (input.remaining() >= 4) {
            output.putFloat((input.float * multiplier).coerceIn(-1f, 1f))
        }
    }
}
