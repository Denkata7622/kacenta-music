package com.denkata7622.kacenta.music.interfaces

import android.view.View
import com.denkata7622.kacenta.music.db.PlaylistWithSongs

interface IPlaylistClickListener {
    fun onPlaylistClick(playlistWithSongs: PlaylistWithSongs, view: View)
}