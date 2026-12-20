
package com.youssef.royaleai

import android.content.Context
import android.graphics.Bitmap
import android.os.Environment
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class TrainingDataCollector(context: Context) {

    private val folder = File(
        context.getExternalFilesDir(Environment.DIRECTORY_PICTURES),
        "YoussefRoyaleAI/TrainingData"
    )

    private var savedCount = 0

    companion object {
        private const val MAX_IMAGES = 300
        private const val JPEG_QUALITY = 90
    }

    init {
        folder.mkdirs()
        resetCounter()
    }

    @Synchronized
    fun saveFrame(bitmap: Bitmap): File? {
        if (savedCount >= MAX_IMAGES) return null
        if (bitmap.width <= 0 || bitmap.height <= 0) return null

        val timestamp = SimpleDateFormat(
            "yyyyMMdd_HHmmss_SSS",
            Locale.US
        ).format(Date())

        val file = File(folder, "frame_$timestamp.jpg")

        return try {
            FileOutputStream(file).use { output ->
                if (!bitmap.compress(
                        Bitmap.CompressFormat.JPEG,
                        JPEG_QUALITY,
                        output
                    )
                ) {
                    file.delete()
                    return null
                }
            }

            savedCount++
            file
        } catch (e: Exception) {
            file.delete()
            null
        }
    }

    @Synchronized
    fun resetCounter() {
        savedCount = folder.listFiles()
            ?.count { it.extension.equals("jpg", true) } ?: 0
    }

    fun getSavedCount(): Int = savedCount

    fun getFolderPath(): String = folder.absolutePath
}
