package com.frost.time.data

import androidx.compose.ui.graphics.ImageBitmap

/**
 * Decoded app icons, keyed by package.
 *
 * The rows want an [ImageBitmap] to draw, and decoding one is the slowest thing a row can
 * do on first composition. The repository fills this on its load thread before the list is
 * drawn; the rows only read it, so a cold start never decodes an icon on the main thread.
 */
object AppIconCache {
    private val icons = java.util.Collections.synchronizedMap(HashMap<String, ImageBitmap?>())

    fun get(pkg: String): ImageBitmap? = icons[pkg]

    fun put(pkg: String, bitmap: ImageBitmap?) {
        icons[pkg] = bitmap
    }
}
