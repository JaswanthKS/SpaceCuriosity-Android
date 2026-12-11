package com.spacecuriosity.app.data

import android.content.Context
import java.io.File

/**
 * The last copy of each feed, kept on the phone so screens can show it at once while a fresh copy
 * downloads, and still show something when the phone is offline.
 */
object DiskCache {
    @Volatile private var dir: File? = null

    fun attach(context: Context) {
        if (dir == null) dir = File(context.applicationContext.filesDir, "feed-cache").apply { mkdirs() }
    }

    fun read(name: String): String? =
        runCatching { dir?.let { File(it, name) }?.takeIf { it.isFile }?.readText() }.getOrNull()

    fun write(name: String, text: String) {
        runCatching {
            val folder = dir ?: return
            val temp = File(folder, "$name.tmp")
            temp.writeText(text)
            if (!temp.renameTo(File(folder, name))) temp.delete()
        }
    }
}
