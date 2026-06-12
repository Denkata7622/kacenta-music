package com.denkata7622.kacenta.music.model.smartplaylist

import com.denkata7622.kacenta.music.App
import com.denkata7622.kacenta.music.R
import com.denkata7622.kacenta.music.model.Song
import kotlinx.parcelize.Parcelize
import org.koin.core.component.KoinComponent

@Parcelize
class HistoryPlaylist : AbsSmartPlaylist(
    name = App.getContext().getString(R.string.history),
    iconRes = R.drawable.ic_history
), KoinComponent {

    override fun songs(): List<Song> {
        return topPlayedRepository.recentlyPlayedTracks()
    }
}