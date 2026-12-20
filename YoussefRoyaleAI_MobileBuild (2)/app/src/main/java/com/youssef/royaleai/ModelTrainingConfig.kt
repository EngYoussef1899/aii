
package com.youssef.royaleai

data class ModelTrainingConfig(
    val modelName: String = "YoussefRoyaleAI",
    val inputWidth: Int = 320,
    val inputHeight: Int = 320,
    val confidenceThreshold: Float = 0.80f,
    val epochs: Int = 100,
    val batchSize: Int = 16,
    val learningRate: Float = 0.001f,
    val labels: List<String> = listOf(
        "knight",
        "archer",
        "giant",
        "golem",
        "hog_rider",
        "wizard",
        "witch",
        "minion",
        "skeleton",
        "tower",
        "king_tower"
    )
) {
    init {
        require(inputWidth > 0)
        require(inputHeight > 0)
        require(epochs > 0)
        require(batchSize > 0)
        require(learningRate > 0f)
        require(confidenceThreshold in 0f..1f)
        require(labels.isNotEmpty())
        require(labels.distinct().size == labels.size)
    }
}
