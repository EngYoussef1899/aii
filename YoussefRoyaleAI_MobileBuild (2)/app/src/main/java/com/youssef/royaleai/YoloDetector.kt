package com.youssef.royaleai

import android.content.Context
import android.graphics.Bitmap
import org.tensorflow.lite.Interpreter
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.max
import kotlin.math.min

data class YoloDetection(
    val className: String,
    val confidence: Float,
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float
)

class YoloDetector(context: Context) {

    companion object {
        private const val INPUT_SIZE = 416
        private const val CONFIDENCE_LIMIT = 0.45f
        private const val IOU_LIMIT = 0.45f
    }

    private val labels = context.assets
        .open("labels.txt")
        .bufferedReader()
        .useLines { lines ->
            lines.map { it.trim() }
                .filter { it.isNotEmpty() }
                .toList()
        }

    private val interpreter: Interpreter

    init {
        val modelBytes = context.assets.open("best.tflite").use {
            it.readBytes()
        }

        val modelBuffer = ByteBuffer
            .allocateDirect(modelBytes.size)
            .order(ByteOrder.nativeOrder())

        modelBuffer.put(modelBytes)
        modelBuffer.rewind()

        interpreter = Interpreter(modelBuffer)
        interpreter.allocateTensors()
    }

    fun detect(bitmap: Bitmap): List<YoloDetection> {
        val resized = Bitmap.createScaledBitmap(
            bitmap,
            INPUT_SIZE,
            INPUT_SIZE,
            true
        )

        val input = ByteBuffer.allocateDirect(
            1 * INPUT_SIZE * INPUT_SIZE * 3 * 4
        ).order(ByteOrder.nativeOrder())

        val pixels = IntArray(INPUT_SIZE * INPUT_SIZE)
        resized.getPixels(
            pixels, 0, INPUT_SIZE, 0, 0,
            INPUT_SIZE, INPUT_SIZE
        )

        for (pixel in pixels) {
            input.putFloat(((pixel shr 16) and 255) / 255f)
            input.putFloat(((pixel shr 8) and 255) / 255f)
            input.putFloat((pixel and 255) / 255f)
        }

        input.rewind()

        if (resized !== bitmap) resized.recycle()

        val outputShape = interpreter.getOutputTensor(0).shape()
        val channels = outputShape[1]
        val boxCount = outputShape[2]

        val output = Array(1) {
            Array(channels) {
                FloatArray(boxCount)
            }
        }

        interpreter.run(input, output)

        val results = mutableListOf<YoloDetection>()

        for (i in 0 until boxCount) {
            val centerX = output[0][0][i]
            val centerY = output[0][1][i]
            val width = output[0][2][i]
            val height = output[0][3][i]

            var bestClass = -1
            var bestScore = 0f

            for (c in 4 until channels) {
                val score = output[0][c][i]
                if (score > bestScore) {
                    bestScore = score
                    bestClass = c - 4
                }
            }

            if (bestScore < CONFIDENCE_LIMIT) continue
            if (bestClass !in labels.indices) continue

            val scaleX = bitmap.width.toFloat() / INPUT_SIZE
            val scaleY = bitmap.height.toFloat() / INPUT_SIZE

            val left = ((centerX - width / 2f) * scaleX)
                .coerceIn(0f, bitmap.width.toFloat())
            val top = ((centerY - height / 2f) * scaleY)
                .coerceIn(0f, bitmap.height.toFloat())
            val right = ((centerX + width / 2f) * scaleX)
                .coerceIn(0f, bitmap.width.toFloat())
            val bottom = ((centerY + height / 2f) * scaleY)
                .coerceIn(0f, bitmap.height.toFloat())

            results.add(
                YoloDetection(
                    className = labels[bestClass],
                    confidence = bestScore,
                    left = left,
                    top = top,
                    right = right,
                    bottom = bottom
                )
            )
        }

        return applyNms(results)
    }

    private fun applyNms(
        detections: List<YoloDetection>
    ): List<YoloDetection> {
        val remaining = detections
            .sortedByDescending { it.confidence }
            .toMutableList()

        val selected = mutableListOf<YoloDetection>()

        while (remaining.isNotEmpty()) {
            val best = remaining.removeAt(0)
            selected.add(best)

            val iterator = remaining.iterator()

            while (iterator.hasNext()) {
                val other = iterator.next()

                if (best.className == other.className &&
                    intersectionOverUnion(best, other) > IOU_LIMIT
                ) {
                    iterator.remove()
                }
            }
        }

        return selected
    }

    private fun intersectionOverUnion(
        a: YoloDetection,
        b: YoloDetection
    ): Float {
        val left = max(a.left, b.left)
        val top = max(a.top, b.top)
        val right = min(a.right, b.right)
        val bottom = min(a.bottom, b.bottom)

        val intersection = max(0f, right - left) *
                max(0f, bottom - top)

        val areaA = (a.right - a.left) * (a.bottom - a.top)
        val areaB = (b.right - b.left) * (b.bottom - b.top)

        val union = areaA + areaB - intersection

        return if (union <= 0f) 0f else intersection / union
    }

    fun close() {
        interpreter.close()
    }
}
