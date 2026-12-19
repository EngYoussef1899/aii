
package com.youssef.royaleai

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

class TrainingDataLabeler(context: Context) {

    private val root = File(
        context.getExternalFilesDir(null),
        "YoussefRoyaleAI"
    )

    private val imagesFolder = File(root, "TrainingData")
    private val labelsFile = File(root, "training_labels.json")

    private val labels = JSONArray()

    init {
        root.mkdirs()
        loadExistingLabels()
    }

    private fun loadExistingLabels() {
        if (!labelsFile.exists()) return

        try {
            val old = JSONArray(labelsFile.readText())
            for (i in 0 until old.length()) {
                labels.put(old.getJSONObject(i))
            }
        } catch (_: Exception) {
            // Keep the current labels if the file is invalid.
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

        val image = File(imagesFolder, imageName)

        if (!image.exists()) return false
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
            put("label", cardName)
            put("type", objectType)
            put("center_x", centerX)
            put("center_y", centerY)
        }

        labels.put(item)
        return save()
    }

    @Synchronized
    private fun save(): Boolean {
        return try {
            labelsFile.writeText(
                JSONObject().apply {
                    put("version", 1)
                    put("labels", labels)
                }.toString(2)
            )
            true
        } catch (_: Exception) {
            false
        }
    }

    fun getLabelCount(): Int = labels.length()

    fun getLabelsPath(): String = labelsFile.absolutePath
}
