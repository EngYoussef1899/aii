
package com.youssef.royaleai

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

class TrainingDatasetBuilder(context: Context) {

    private val root = File(
        context.getExternalFilesDir(null),
        "YoussefRoyaleAI"
    )

    private val images = File(root, "TrainingData")
    private val labelsFile = File(root, "training_labels.json")
    private val datasetFile = File(root, "training_dataset.jsonl")

    fun build(): Result<Int> {
        return runCatching {
            require(labelsFile.exists()) {
                "ملف التصنيفات غير موجود"
            }

            val data = JSONObject(labelsFile.readText())
            val labels = data.optJSONArray("labels")
                ?: JSONArray()

            val lines = mutableListOf<String>()
            val seen = mutableSetOf<String>()

            for (i in 0 until labels.length()) {
                val item = labels.getJSONObject(i)
                val imageName = item.optString("image")

                if (imageName.isBlank() || !seen.add(imageName)) {
                    continue
                }

                val imageFile = File(images, imageName)

                if (!imageFile.isFile || imageFile.length() == 0L) {
                    continue
                }

                val x = item.optDouble("center_x", -1.0)
                val y = item.optDouble("center_y", -1.0)

                if (x !in 0.0..1.0 || y !in 0.0..1.0) {
                    continue
                }

                val output = JSONObject().apply {
                    put("image", imageName)
                    put("label", item.optString("label"))
                    put("type", item.optString("type"))
                    put("center_x", x)
                    put("center_y", y)
                }

                lines.add(output.toString())
            }

            require(lines.isNotEmpty()) {
                "لا توجد صور مصنفة وصالحة للتدريب"
            }

            val temporary = File(root, "training_dataset.tmp")
            temporary.writeText(lines.joinToString("\n") + "\n")

            if (!temporary.renameTo(datasetFile)) {
                datasetFile.writeText(temporary.readText())
                temporary.delete()
            }

            lines.size
        }
    }

    fun getDatasetPath(): String = datasetFile.absolutePath
}
