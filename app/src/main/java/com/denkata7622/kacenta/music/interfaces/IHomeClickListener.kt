package com.denkata7622.kacenta.music.interfaces

import com.denkata7622.kacenta.music.model.Album
import com.denkata7622.kacenta.music.model.Artist
import com.denkata7622.kacenta.music.model.Genre

interface IHomeClickListener {
    fun onAlbumClick(album: Album)

    fun onArtistClick(artist: Artist)

    fun onGenreClick(genre: Genre)
}