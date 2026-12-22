package com.hiagomoreno.wallpaper

import android.app.WallpaperManager
import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.documentfile.provider.DocumentFile
import java.io.ByteArrayInputStream
import java.io.IOException

/** Escolhe uma imagem da pasta configurada e aplica como wallpaper. */
object WallpaperChanger {
    private const val TAG = "WallpaperChanger"
    private const val MAX_ATTEMPTS = 5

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

    /** Só uma troca por vez: a automática e o botão "Trocar agora" escrevem no mesmo arquivo. */
    @Synchronized
    fun changeNow(context: Context): Outcome {
        val prefs = Prefs(context)
        val folder = prefs.folderUri ?: return Outcome.Failed("Nenhuma pasta escolhida")
        val images = try {
            listImages(context, folder)
        } catch (e: SecurityException) {
            return Outcome.Failed("Sem permissão para ler a pasta. Escolha a pasta de novo.")
        }
        if (images.isEmpty()) return Outcome.Failed("Nenhuma imagem encontrada na pasta")

        // Uma imagem que não abre é pulada, para a troca não ficar presa nela.
        var failure = Outcome.Failed("Não foi possível abrir as imagens da pasta")
        repeat(minOf(MAX_ATTEMPTS, images.size)) {
            val next = pickNext(images, prefs.lastImage, prefs.random)
            prefs.lastImage = next.uri.toString()
            try {
                val png = loadForScreen(context, next.uri)
                if (png != null) return applyOrFail(context, png, prefs.target, next.name ?: "imagem")
                failure = Outcome.Failed("Não foi possível abrir ${next.name}")
            } catch (e: Exception) {
                Log.e(TAG, "Falha ao abrir ${next.uri}", e)
                failure = Outcome.Failed("Não foi possível abrir ${next.name}")
            } catch (e: OutOfMemoryError) {
                Log.e(TAG, "Sem memória para abrir a imagem", e)
                failure = Outcome.Failed("Imagem grande demais: ${next.name}")
            }
        }
        return failure
    }

    private fun applyOrFail(context: Context, png: ByteArray, target: Prefs.Target, name: String): Outcome =
        try {
            apply(context, png, target)
            Outcome.Changed(name)
        } catch (e: Exception) {
            Log.e(TAG, "Falha ao trocar wallpaper", e)
            Outcome.Failed(e.message ?: e.javaClass.simpleName)
        }

    private fun pickNext(images: List<DocumentFile>, last: String?, random: Boolean): DocumentFile {
        val lastIndex = images.indexOfFirst { it.uri.toString() == last }
        if (!random) return images[(lastIndex + 1) % images.size]
        if (images.size == 1) return images[0]
        var i: Int
        do { i = images.indices.random() } while (i == lastIndex)
        return images[i]
    }

    private fun loadForScreen(context: Context, uri: Uri): ByteArray? {
        val metrics = context.resources.displayMetrics
        val screenW = minOf(metrics.widthPixels, metrics.heightPixels)
        val screenH = maxOf(metrics.widthPixels, metrics.heightPixels)
        return ImageFitter.toWallpaperPng(screenW, screenH) { context.contentResolver.openInputStream(uri) }
    }

    /**
     * Entrega ao sistema um PNG já pronto. O setBitmap comprimiria a imagem direto no arquivo de
     * wallpaper do sistema, o que leva segundos: se o Android encerrasse o app nesse meio-tempo, o
     * arquivo ficaria pela metade e o wallpaper sumiria.
     */
    private fun apply(context: Context, png: ByteArray, target: Prefs.Target) {
        val flags = when (target) {
            Prefs.Target.BOTH -> WallpaperManager.FLAG_SYSTEM or WallpaperManager.FLAG_LOCK
            Prefs.Target.HOME -> WallpaperManager.FLAG_SYSTEM
            Prefs.Target.LOCK -> WallpaperManager.FLAG_LOCK
        }
        val id = WallpaperManager.getInstance(context).setStream(ByteArrayInputStream(png), null, true, flags)
        if (id == 0) throw IOException("O Android recusou a troca do wallpaper")
    }
}
