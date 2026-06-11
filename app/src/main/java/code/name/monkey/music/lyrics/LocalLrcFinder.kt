package code.name.monkey.music.lyrics

import java.io.File

class LocalLrcFinder {
    fun find(audioPath: String): File? {
        if (audioPath.startsWith("content://")) return null
        val audio = File(audioPath)
        return audio.parentFile?.listFiles()?.firstOrNull {
            it.isFile &&
                it.extension.equals("lrc", true) &&
                it.nameWithoutExtension.equals(audio.nameWithoutExtension, true)
        }
    }
}
