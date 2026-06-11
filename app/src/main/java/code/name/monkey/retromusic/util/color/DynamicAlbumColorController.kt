package code.name.monkey.retromusic.util.color

import android.content.Context
import android.graphics.drawable.ColorDrawable
import code.name.monkey.retromusic.extensions.surfaceColor
import code.name.monkey.retromusic.util.PreferenceUtil

class DynamicAlbumColorController {
    fun resolve(context: Context, albumColor: MediaNotificationProcessor): MediaNotificationProcessor {
        val fallback = MediaNotificationProcessor(context, ColorDrawable(context.surfaceColor()))
        return select(PreferenceUtil.isAdaptiveColor, albumColor, fallback)
    }

    internal fun <T> select(enabled: Boolean, albumColor: T, fallbackColor: T): T =
        if (enabled) albumColor else fallbackColor
}
