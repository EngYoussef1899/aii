
package com.youssef.royaleai

import android.content.Context
import android.os.Environment
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

class TrainingDatasetBuilder(context: Context) {

    private val root = File(
        context.getExternalFilesDir(Environment.DIRECTORY_PICTURES),
        "YoussefRoyaleAI"
    )

    private val images = File(root, "TrainingData")
    private val labelsFile = File(root, "training_labels.json")
    private val datasetFile = File(root, "training_dataset.jsonl")

    fun build(): Result<Int> = runCatching {
        require(labelsFile.isFile) {
            "ملف التصنيفات غير موجود"
        }

        val data = JSONObject(labelsFile.readText())
        val labels = data.optJSONArray("labels") ?: JSONArray()

        val lines = mutableListOf<String>()

        for (i in 0 until labels.length()) {
            val item = labels.getJSONObject(i)

            val imageName = item.optString("image")
            val label = item.optString("label")
            val type = item.optString("type")

            if (imageName.isBlank() ||
                imageName.contains("/") ||
                imageName.contains("\\") ||
                label.isBlank()
            ) continue

            val imageFile = File(images, imageName)

            if (!imageFile.isFile || imageFile.length() == 0L) {
                continue
            }

            val x = item.optDouble("center_x", -1.0)
            val y = item.optDouble("center_y", -1.0)

            if (x !in 0.0..1.0 || y !in 0.0..1.0) {
                continue
            }

            val validTypes = setOf(
                "card", "enemy", "friendly", "tower", "elixir"
            )

            if (type !in validTypes) continue

            val output = JSONObject().apply {
                put("image", imageName)
                put("label", label)
                put("type", type)
                put("center_x", x)
                put("center_y", y)
            }

            lines.add(output.toString())
        }

        require(lines.isNotEmpty()) {
            "لا توجد صور مصنفة وصالحة"
        }

        root.mkdirs()

        val temporary = File(root, "training_dataset.tmp")
        temporary.writeText(lines.joinToString("\n") + "\n")

        if (!temporary.renameTo(datasetFile)) {
            temporary.copyTo(datasetFile, overwrite = true)
            temporary.delete()
        }

        lines.size
    }

    fun getDatasetPath(): String = datasetFile.absolutePath
}
