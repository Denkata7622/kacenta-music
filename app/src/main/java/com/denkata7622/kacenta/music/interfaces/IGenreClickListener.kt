package com.denkata7622.kacenta.music.interfaces

import android.view.View
import com.denkata7622.kacenta.music.model.Genre

interface IGenreClickListener {
    fun onClickGenre(genre: Genre, view: View)
}