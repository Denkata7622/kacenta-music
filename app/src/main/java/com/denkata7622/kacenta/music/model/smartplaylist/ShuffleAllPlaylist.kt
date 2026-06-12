package com.denkata7622.kacenta.music.model.smartplaylist

import com.denkata7622.kacenta.music.App
import com.denkata7622.kacenta.music.R
import com.denkata7622.kacenta.music.model.Song
import kotlinx.parcelize.Parcelize

@Parcelize
class ShuffleAllPlaylist : AbsSmartPlaylist(
    name = App.getContext().getString(R.string.action_shuffle_all),
    iconRes = R.drawable.ic_shuffle
) {
    override fun songs(): List<Song> {
        return songRepository.songs()
    }
}