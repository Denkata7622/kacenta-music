package com.denkata7622.kacenta.music.model.smartplaylist

import androidx.annotation.DrawableRes
import com.denkata7622.kacenta.music.R
import com.denkata7622.kacenta.music.model.AbsCustomPlaylist

abstract class AbsSmartPlaylist(
    name: String,
    @DrawableRes val iconRes: Int = R.drawable.ic_queue_music
) : AbsCustomPlaylist(
    id = PlaylistIdGenerator(name, iconRes),
    name = name
)