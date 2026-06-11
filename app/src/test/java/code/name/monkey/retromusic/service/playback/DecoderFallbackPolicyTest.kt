package code.name.monkey.retromusic.service.playback

import com.google.android.exoplayer2.PlaybackException
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DecoderFallbackPolicyTest {
    @Test
    fun detectsGenericAndVirtualBoxFingerprints() {
        assertTrue(DecoderFallbackPolicy.isEmulator("google/sdk_gphone64_x86_64/generic"))
        assertTrue(DecoderFallbackPolicy.isEmulator("vbox86p-userdebug"))
    }

    @Test
    fun doesNotTreatSamsungFingerprintAsEmulator() {
        assertFalse(DecoderFallbackPolicy.isEmulator("samsung/a34x/a34xeea"))
    }

    @Test
    fun identifiesDecoderErrors() {
        assertTrue(
            DecoderFallbackPolicy.isDecoderErrorCode(
                PlaybackException.ERROR_CODE_DECODING_FAILED,
            ),
        )
    }

    @Test
    fun ignoresNonDecoderErrors() {
        assertFalse(
            DecoderFallbackPolicy.isDecoderErrorCode(
                PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND,
            ),
        )
    }
}
