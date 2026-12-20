
package com.youssef.royaleai

import android.content.Context
import android.os.Environment
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

class TrainingDataLabeler(context: Context) {

    private val root = File(
        context.getExternalFilesDir(Environment.DIRECTORY_PICTURES),
        "YoussefRoyaleAI"
    )

    private val imagesFolder = File(root, "TrainingData")
    private val labelsFile = File(root, "training_labels.json")

    private val labels = JSONArray()

    init {
        root.mkdirs()
        imagesFolder.mkdirs()
        loadExistingLabels()
    }

    private fun loadExistingLabels() {
        if (!labelsFile.exists()) return

        try {
            val content = labelsFile.readText()
            val json = content.trim()

            when {
                json.startsWith("{") -> {
                    val old = JSONObject(json).optJSONArray("labels")
                        ?: JSONArray()

                    for (i in 0 until old.length()) {
                        labels.put(old.getJSONObject(i))
                    }
                }

                json.startsWith("[") -> {
                    val old = JSONArray(json)

                    for (i in 0 until old.length()) {
                        labels.put(old.getJSONObject(i))
                    }
                }
            }
        } catch (_: Exception) {
            // لا نحذف ملف التصنيفات إذا كانت قراءته غير ممكنة.
        }
    }

    @Synchronized
    fun labelImage(
        imageName: String,
        cardName: String,
        objectType: String,
        centerX: Float,
        centerY: Float
    ): Boolean {

        if (imageName.isBlank() ||
            imageName.contains("/") ||
            imageName.contains("\\")
        ) return false

        val image = File(imagesFolder, imageName)

        if (!image.exists() || !image.isFile) return false
        if (cardName.isBlank()) return false

        if (centerX !in 0f..1f || centerY !in 0f..1f) {
            return false
        }

        val validTypes = setOf(
            "card",
            "enemy",
            "friendly",
            "tower",
            "elixir"
        )

        if (objectType !in validTypes) return false

        val item = JSONObject().apply {
            put("image", imageName)
            put("label", cardName.trim())
            put("type", objectType)
            put("center_x", centerX)
            put("center_y", centerY)
        }

        labels.put(item)

        if (!save()) {
            labels.remove(labels.length() - 1)
            return false
        }

        return true
    }

    @Synchronized
    private fun save(): Boolean {
        return try {
            val output = JSONObject().apply {
                put("version", 1)
                put("labels", labels)
            }

            val temporaryFile = File(root, "training_labels.tmp")
            temporaryFile.writeText(output.toString(2))

            if (labelsFile.exists() && !labelsFile.delete()) {
                temporaryFile.delete()
                return false
            }

            if (!temporaryFile.renameTo(labelsFile)) {
                temporaryFile.copyTo(labelsFile, overwrite = true)
                temporaryFile.delete()
            }

            true
        } catch (_: Exception) {
            false
        }
    }

    fun getLabelCount(): Int = labels.length()

    fun getLabelsPath(): String = labelsFile.absolutePath
}
