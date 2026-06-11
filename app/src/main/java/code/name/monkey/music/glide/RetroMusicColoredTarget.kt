/*
 * Copyright (c) 2020 Hemanth Savarla.
 *
 * Licensed under the GNU General Public License v3
 *
 * This is free software: you can redistribute it and/or modify it
 * under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or (at your option) any later version.
 *
 * This software is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY;
 * without even the implied warranty of MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.
 * See the GNU General Public License for more details.
 *
 */
package code.name.monkey.music.glide

import android.graphics.drawable.Drawable
import android.widget.ImageView
import code.name.monkey.retromusic.App
import code.name.monkey.retromusic.extensions.colorControlNormal
import code.name.monkey.music.glide.palette.BitmapPaletteTarget
import code.name.monkey.music.glide.palette.BitmapPaletteWrapper
import code.name.monkey.music.util.color.MediaNotificationProcessor
import com.bumptech.glide.request.transition.Transition

abstract class RetroMusicColoredTarget(view: ImageView) : code.name.monkey.music.glide.palette.BitmapPaletteTarget(view) {

    protected val defaultFooterColor: Int
        get() = getView().context.colorControlNormal()

    abstract fun onColorReady(colors: code.name.monkey.music.util.color.MediaNotificationProcessor)

    override fun onLoadFailed(errorDrawable: Drawable?) {
        super.onLoadFailed(errorDrawable)
        onColorReady(code.name.monkey.music.util.color.MediaNotificationProcessor.errorColor(App.getContext()))
    }

    override fun onResourceReady(
        resource: code.name.monkey.music.glide.palette.BitmapPaletteWrapper,
        transition: Transition<in code.name.monkey.music.glide.palette.BitmapPaletteWrapper>?
    ) {
        super.onResourceReady(resource, transition)
        code.name.monkey.music.util.color.MediaNotificationProcessor(App.getContext()).getPaletteAsync({
            onColorReady(it)
        }, resource.bitmap)
    }
}
