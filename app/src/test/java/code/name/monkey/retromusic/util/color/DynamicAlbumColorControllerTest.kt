package code.name.monkey.retromusic.util.color

import org.junit.Assert.assertEquals
import org.junit.Test

class DynamicAlbumColorControllerTest {
    private val controller = DynamicAlbumColorController()

    @Test
    fun enabledUsesAlbumColor() {
        assertEquals("album", controller.select(true, "album", "theme"))
    }

    @Test
    fun disabledUsesThemeFallback() {
        assertEquals("theme", controller.select(false, "album", "theme"))
    }
}
