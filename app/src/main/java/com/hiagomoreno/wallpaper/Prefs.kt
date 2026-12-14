package com.hiagomoreno.wallpaper

import android.content.Context
import android.net.Uri
import androidx.core.content.edit

/** Configurações do app guardadas em SharedPreferences. */
class Prefs(context: Context) {
    private val sp = context.applicationContext.getSharedPreferences("settings", Context.MODE_PRIVATE)

    var folderUri: Uri?
        get() = sp.getString(KEY_FOLDER, null)?.let(Uri::parse)
        set(value) = sp.edit { putString(KEY_FOLDER, value?.toString()) }

    var intervalMinutes: Long
        get() = sp.getLong(KEY_INTERVAL, 60L)
        set(value) = sp.edit { putLong(KEY_INTERVAL, value) }

    var target: Target
        get() = Target.entries.getOrElse(sp.getInt(KEY_TARGET, 0)) { Target.BOTH }
        set(value) = sp.edit { putInt(KEY_TARGET, value.ordinal) }

    var random: Boolean
        get() = sp.getBoolean(KEY_RANDOM, true)
        set(value) = sp.edit { putBoolean(KEY_RANDOM, value) }

    var enabled: Boolean
        get() = sp.getBoolean(KEY_ENABLED, false)
        set(value) = sp.edit { putBoolean(KEY_ENABLED, value) }

    /** Última imagem usada, para seguir a ordem ou evitar repetir. */
    var lastImage: String?
        get() = sp.getString(KEY_LAST, null)
        set(value) = sp.edit { putString(KEY_LAST, value) }

    enum class Target { BOTH, HOME, LOCK }

    private companion object {
        const val KEY_FOLDER = "folder_uri"
        const val KEY_INTERVAL = "interval_minutes"
        const val KEY_TARGET = "target"
        const val KEY_RANDOM = "random"
        const val KEY_ENABLED = "enabled"
        const val KEY_LAST = "last_image"
    }
}
