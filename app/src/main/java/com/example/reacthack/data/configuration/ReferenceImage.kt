package com.example.reacthack.data.configuration

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The picker grants temporary read access. Never copy the image to disk or persist its URI. */
internal suspend fun loadReferenceImage(resolver: ContentResolver, uri: Uri): Bitmap =
    withContext(Dispatchers.IO) {
        val maxEdge = 2560
        if (Build.VERSION.SDK_INT >= 28) {
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(resolver, uri)) { decoder, info, _
                ->
                val longest = maxOf(info.size.width, info.size.height)
                if (longest > maxEdge) {
                    val factor = maxEdge.toDouble() / longest
                    decoder.setTargetSize(
                        maxOf(1, (info.size.width * factor).toInt()),
                        maxOf(1, (info.size.height * factor).toInt()),
                    )
                }
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            }
        } else {
            val options =
                BitmapFactory.Options().apply {
                    inJustDecodeBounds = true
                    inSampleSize = 1
                }
            fun decode() =
                resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
            decode()
            require(options.outWidth > 0 && options.outHeight > 0)
            while (
                maxOf(options.outWidth, options.outHeight) / options.inSampleSize > maxEdge
            ) options.inSampleSize *= 2
            options.inJustDecodeBounds = false
            requireNotNull(decode())
        }
    }
