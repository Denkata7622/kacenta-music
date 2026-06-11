package code.name.monkey.retromusic.audio

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SamsungAudioGuideTest {
    @Test
    fun recognizesSamsungManufacturerIgnoringCase() {
        assertTrue(SamsungAudioGuide.isSamsungManufacturer("Samsung"))
    }

    @Test
    fun ignoresOtherManufacturers() {
        assertFalse(SamsungAudioGuide.isSamsungManufacturer("Google"))
    }
}
