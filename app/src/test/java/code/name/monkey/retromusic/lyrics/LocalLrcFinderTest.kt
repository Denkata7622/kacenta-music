package code.name.monkey.retromusic.lyrics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class LocalLrcFinderTest {
    @get:Rule
    val folder = TemporaryFolder()
    private val finder = LocalLrcFinder()

    @Test
    fun findsSameNameLrc() {
        val audio = folder.newFile("Song.flac")
        val lrc = folder.newFile("Song.lrc")
        assertEquals(lrc, finder.find(audio.path))
    }

    @Test
    fun matchesExtensionIgnoringCase() {
        val audio = folder.newFile("Song.mp3")
        val lrc = folder.newFile("Song.LRC")
        assertEquals(lrc, finder.find(audio.path))
    }

    @Test
    fun matchesBaseNameIgnoringCase() {
        val audio = folder.newFile("song.mp3")
        val lrc = folder.newFile("SONG.lrc")
        assertEquals(lrc, finder.find(audio.path))
    }

    @Test
    fun ignoresDifferentName() {
        val audio = folder.newFile("Song.mp3")
        folder.newFile("Other.lrc")
        assertNull(finder.find(audio.path))
    }

    @Test
    fun ignoresTxtFiles() {
        val audio = folder.newFile("Song.mp3")
        folder.newFile("Song.txt")
        assertNull(finder.find(audio.path))
    }

    @Test
    fun ignoresContentUris() {
        assertNull(finder.find("content://media/external/audio/1"))
    }
}
