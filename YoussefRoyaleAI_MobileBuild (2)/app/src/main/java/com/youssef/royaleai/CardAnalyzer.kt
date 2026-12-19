
package com.youssef.royaleai

data class Card(
    val id: String,
    val name: String,
    val elixir: Int
)

data class CardSuggestion(
    val cardName: String,
    val reason: String
)

class CardAnalyzer {

    fun analyze(
        hand: List<Card>,
        availableElixir: Int
    ): CardSuggestion? {

        if (hand.isEmpty() || availableElixir !in 0..10) {
            return null
        }

        val playableCards = hand.filter {
            it.elixir in 1..availableElixir
        }

        if (playableCards.isEmpty()) {
            return null
        }

        val selected = playableCards.minByOrNull {
            it.elixir
        } ?: return null

        return CardSuggestion(
            cardName = selected.name,
            reason = "البطاقة متاحة حسب الإكسير الحالي"
        )
    }
}

