
package com.youssef.royaleai

import android.graphics.Bitmap

data class DetectedObject(
    val label: String,
    val confidence: Float,
    val centerX: Float,
    val centerY: Float
)

data class VisualGameState(
    val cards: List<DetectedObject>,
    val enemies: List<DetectedObject>,
    val elixir: Int?,
    val ready: Boolean
)

data class PlacementSuggestion(
    val cardName: String,
    val x: Float,
    val y: Float,
    val reason: String,
    val confidence: Float
)

interface VisualModel {
    fun analyze(bitmap: Bitmap): VisualGameState
}

class VisualAnalysis(
    private val model: VisualModel
) {
    fun analyzeFrame(bitmap: Bitmap): PlacementSuggestion? {
        val state = model.analyze(bitmap)

        if (!state.ready || state.cards.isEmpty()) {
            return null
        }

        val card = state.cards
            .filter { it.confidence >= 0.80f }
            .maxByOrNull { it.confidence }
            ?: return null

        return PlacementSuggestion(
            cardName = card.label,
            x = card.centerX.coerceIn(0f, 1f),
            y = card.centerY.coerceIn(0f, 1f),
            reason = "تم التعرف على البطاقة بصرياً",
            confidence = card.confidence
        )
    }
}
