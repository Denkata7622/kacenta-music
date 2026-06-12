package com.denkata7622.kacenta.music.model.smartplaylist

import com.denkata7622.kacenta.music.App
import com.denkata7622.kacenta.music.R
import com.denkata7622.kacenta.music.model.Song
import kotlinx.parcelize.Parcelize

@Parcelize
class LastAddedPlaylist : AbsSmartPlaylist(
    name = App.getContext().getString(R.string.last_added),
    iconRes = R.drawable.ic_library_add
) {
    override fun songs(): List<Song> {
        return lastAddedRepository.recentSongs()
    }
}