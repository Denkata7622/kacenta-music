package code.name.monkey.retromusic.replaygain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LoudnormOutputParserTest {
    private val parser = LoudnormOutputParser()

    @Test
    fun parsesFfmpegJsonFromLogs() {
        val result = parser.parse("""noise {"input_i":"-20.25","input_tp":"-2.50"} tail""")!!
        assertEquals(-20.25f, result.integratedLufs)
        assertEquals(-2.5f, result.truePeakDb)
        assertEquals(4.25f, result.gainDb)
    }

    @Test
    fun parsesLocaleIndependentDecimals() {
        assertEquals(-18.75f, parser.parse("""{"input_i":"-18.75","input_tp":"-1.0"}""")!!.integratedLufs)
    }

    @Test
    fun rejectsMissingFields() {
        assertNull(parser.parse("""{"input_i":"-18.0"}"""))
    }

    @Test
    fun rejectsMalformedOutput() {
        assertNull(parser.parse("not json"))
    }
}
