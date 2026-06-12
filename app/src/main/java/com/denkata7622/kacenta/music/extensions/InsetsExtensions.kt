package com.denkata7622.kacenta.music.extensions

import androidx.core.view.WindowInsetsCompat
import com.denkata7622.kacenta.music.util.PreferenceUtil
import com.denkata7622.kacenta.music.util.RetroUtil

fun WindowInsetsCompat?.getBottomInsets(): Int {
    return if (PreferenceUtil.isFullScreenMode) {
        return 0
    } else {
        this?.getInsets(WindowInsetsCompat.Type.systemBars())?.bottom ?: RetroUtil.navigationBarHeight
    }
}
