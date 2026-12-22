package com.hiagomoreno.wallpaper

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorSpace
import android.graphics.Matrix
import android.graphics.Paint
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import kotlin.math.max

/** Prepara uma imagem para virar wallpaper sem gastar memória além do necessário. */
object ImageFitter {
    /** A imagem decodificada pode ter no máximo este número de vezes os pixels da tela. */
    private const val MAX_SCREENS = 4L

    /**
     * Decodifica a imagem, recorta no centro para [width] x [height] e devolve um PNG completo.
     * Devolve null se o arquivo não for uma imagem que o Android consiga ler.
     */
    fun toWallpaperPng(width: Int, height: Int, open: () -> InputStream?): ByteArray? {
        val src = decode(width, height, open) ?: return null
        val fitted = try {
            centerCrop(src, width, height)
        } finally {
            src.recycle()
        }
        try {
            val out = ByteArrayOutputStream()
            if (!fitted.compress(Bitmap.CompressFormat.PNG, 100, out)) {
                throw IOException("Não foi possível preparar a imagem")
            }
            return out.toByteArray()
        } finally {
            fitted.recycle()
        }
    }

    /**
     * Quanto reduzir a imagem ao decodificar. Mantém resolução suficiente para cobrir a tela, mas
     * reduz mais quando a imagem é tão grande (108 MP, panorâmica) que poderia esgotar a memória.
     */
    fun sampleSize(srcW: Int, srcH: Int, width: Int, height: Int): Int {
        val maxPixels = MAX_SCREENS * width * height
        var sample = 1
        while (
            (srcW / (sample * 2) >= width && srcH / (sample * 2) >= height) ||
            (srcW / sample).toLong() * (srcH / sample) > maxPixels
        ) {
            sample *= 2
        }
        return sample
    }

    private fun decode(width: Int, height: Int, open: () -> InputStream?): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        open()?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        val opts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize(bounds.outWidth, bounds.outHeight, width, height)
            // Imagens HDR/16 bits ocupariam o dobro da memória.
            inPreferredConfig = Bitmap.Config.ARGB_8888
            inPreferredColorSpace = ColorSpace.get(ColorSpace.Named.SRGB)
        }
        return open()?.use { BitmapFactory.decodeStream(it, null, opts) }
    }

    /** Desenha direto no tamanho final, sem criar uma cópia ampliada da imagem inteira. */
    private fun centerCrop(src: Bitmap, width: Int, height: Int): Bitmap {
        val scale = max(width.toFloat() / src.width, height.toFloat() / src.height)
        val matrix = Matrix().apply {
            setScale(scale, scale)
            postTranslate((width - src.width * scale) / 2, (height - src.height * scale) / 2)
        }
        val out = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        // Fundo opaco: um wallpaper com transparência pode aparecer vazio.
        out.eraseColor(Color.BLACK)
        out.setHasAlpha(false)
        Canvas(out).drawBitmap(src, matrix, Paint(Paint.FILTER_BITMAP_FLAG))
        return out
    }
}
