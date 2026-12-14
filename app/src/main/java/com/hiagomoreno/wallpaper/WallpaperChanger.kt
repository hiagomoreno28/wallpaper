package com.hiagomoreno.wallpaper

import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import androidx.documentfile.provider.DocumentFile
import kotlin.math.max
import kotlin.math.roundToInt

/** Escolhe uma imagem da pasta configurada e aplica como wallpaper. */
object WallpaperChanger {
    private const val TAG = "WallpaperChanger"

    sealed class Outcome {
        data class Changed(val name: String) : Outcome()
        data class Failed(val reason: String) : Outcome()
    }

    fun listImages(context: Context, folder: Uri): List<DocumentFile> {
        val root = DocumentFile.fromTreeUri(context, folder) ?: return emptyList()
        val out = mutableListOf<DocumentFile>()
        fun walk(dir: DocumentFile, depth: Int) {
            for (f in dir.listFiles()) {
                if (f.isDirectory && depth < 3) walk(f, depth + 1)
                else if (f.isFile && f.type?.startsWith("image/") == true) out += f
            }
        }
        walk(root, 0)
        return out.sortedBy { it.uri.toString() }
    }

    fun changeNow(context: Context): Outcome {
        val prefs = Prefs(context)
        val folder = prefs.folderUri ?: return Outcome.Failed("Nenhuma pasta escolhida")
        val images = try {
            listImages(context, folder)
        } catch (e: SecurityException) {
            return Outcome.Failed("Sem permissão para ler a pasta. Escolha a pasta de novo.")
        }
        if (images.isEmpty()) return Outcome.Failed("Nenhuma imagem encontrada na pasta")

        val next = pickNext(images, prefs.lastImage, prefs.random)
        return try {
            val bitmap = decodeForScreen(context, next.uri)
                ?: return Outcome.Failed("Não foi possível abrir ${next.name}")
            apply(context, bitmap, prefs.target)
            bitmap.recycle()
            prefs.lastImage = next.uri.toString()
            Outcome.Changed(next.name ?: "imagem")
        } catch (e: Exception) {
            Log.e(TAG, "Falha ao trocar wallpaper", e)
            Outcome.Failed(e.message ?: e.javaClass.simpleName)
        }
    }

    private fun pickNext(images: List<DocumentFile>, last: String?, random: Boolean): DocumentFile {
        val lastIndex = images.indexOfFirst { it.uri.toString() == last }
        if (!random) return images[(lastIndex + 1) % images.size]
        if (images.size == 1) return images[0]
        var i: Int
        do { i = images.indices.random() } while (i == lastIndex)
        return images[i]
    }

    /** Decodifica reduzindo a resolução e recorta no centro para a proporção da tela. */
    private fun decodeForScreen(context: Context, uri: Uri): Bitmap? {
        val metrics = context.resources.displayMetrics
        val screenW = minOf(metrics.widthPixels, metrics.heightPixels)
        val screenH = maxOf(metrics.widthPixels, metrics.heightPixels)

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var sample = 1
        while (bounds.outWidth / (sample * 2) >= screenW && bounds.outHeight / (sample * 2) >= screenH) {
            sample *= 2
        }
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        val src = context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, opts)
        } ?: return null

        val scale = max(screenW.toFloat() / src.width, screenH.toFloat() / src.height)
        val scaledW = (src.width * scale).roundToInt().coerceAtLeast(screenW)
        val scaledH = (src.height * scale).roundToInt().coerceAtLeast(screenH)
        val scaled = Bitmap.createScaledBitmap(src, scaledW, scaledH, true)
        if (scaled !== src) src.recycle()

        val x = (scaledW - screenW) / 2
        val y = (scaledH - screenH) / 2
        val cropped = Bitmap.createBitmap(scaled, x, y, screenW, screenH)
        if (cropped !== scaled) scaled.recycle()
        return cropped
    }

    private fun apply(context: Context, bitmap: Bitmap, target: Prefs.Target) {
        val wm = WallpaperManager.getInstance(context)
        val flags = when (target) {
            Prefs.Target.BOTH -> WallpaperManager.FLAG_SYSTEM or WallpaperManager.FLAG_LOCK
            Prefs.Target.HOME -> WallpaperManager.FLAG_SYSTEM
            Prefs.Target.LOCK -> WallpaperManager.FLAG_LOCK
        }
        wm.setBitmap(bitmap, null, true, flags)
    }
}
