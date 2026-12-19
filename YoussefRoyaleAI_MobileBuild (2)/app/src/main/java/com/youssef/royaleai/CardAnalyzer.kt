
package com.youssef.royaleai

enum class CardRole {
    WIN_CONDITION,
    TANK,
    TANK_KILLER,
    SPLASH,
    SWARM,
    AIR,
    ANTI_AIR,
    BUILDING,
    SMALL_SPELL,
    BIG_SPELL,
    SPELL,
    SUPPORT,
    DEFENSE
}

enum class ThreatType {
    TANK,
    SWARM,
    AIR,
    RANGED,
    BUILDING_TARGET,
    FAST_ATTACKER
}

enum class Placement {
    DEFENSIVE_CENTER,
    DEFENSIVE_NEAR_TOWER,
    ATTACK_LANE,
    SUPPORT_BEHIND_TOWER,
    SPELL_ON_ENEMY,
    UNKNOWN
}

data class GameCard(
    val id: String,
    val name: String,
    val elixir: Int,
    val roles: Set<CardRole>
)

data class EnemyThreat(
    val name: String,
    val type: ThreatType,
    val danger: Int,
    val nearTower: Boolean
)

data class GameSnapshot(
    val hand: List<GameCard>,
    val elixir: Int,
    val threats: List<EnemyThreat>,
    val towerUnderAttack: Boolean,
    val enemyTowerExposed: Boolean,
    val doubleElixir: Boolean
)

data class CardSuggestion(
    val cardName: String,
    val reason: String,
    val placement: Placement,
    val confidence: Int
)

class CardAnalyzer {

    private data class Evaluation(
        val score: Int,
        val reason: String,
        val placement: Placement,
        val confidence: Int
    )

    fun analyze(state: GameSnapshot): CardSuggestion? {
        if (state.hand.isEmpty()) return null
        if (state.elixir !in 0..10) return null
        if (state.hand.size > 8) return null

        val playableCards = state.hand.filter {
            it.elixir in 1..10 && it.elixir <= state.elixir
        }

        if (playableCards.isEmpty()) return null

        val best = playableCards
            .map { card -> card to evaluate(card, state) }
            .maxByOrNull { it.second.score }
            ?: return null

        if (best.second.score < 2) return null

        return CardSuggestion(
            cardName = best.first.name,
            reason = best.second.reason,
            placement = best.second.placement,
            confidence = best.second.confidence
        )
    }

    private fun evaluate(
        card: GameCard,
        state: GameSnapshot
    ): Evaluation {

        var score = 0
        var reason = "لا توجد معلومات كافية"
        var placement = Placement.UNKNOWN

        val roles = card.roles
        val threats = state.threats

        if (threats.isNotEmpty()) {
            val threat = threats.maxByOrNull { it.danger }!!

            when (threat.type) {
                ThreatType.TANK -> {
                    if (CardRole.TANK_KILLER in roles) {
                        score += 9
                        reason = "مناسبة لمواجهة وحدة ثقيلة"
                    }

                    if (CardRole.BUILDING in roles) {
                        score += 5
                        reason = "قد تساعد على تشتيت الوحدة"
                    }
                }

                ThreatType.SWARM -> {
                    if (CardRole.SPLASH in roles) {
                        score += 9
                        reason = "مناسبة لمواجهة مجموعة وحدات"
                    }

                    if (CardRole.SMALL_SPELL in roles) {
                        score += 7
                        reason = "مناسبة للتعامل مع وحدات متجمعة"
                    }
                }

                ThreatType.AIR -> {
                    if (CardRole.ANTI_AIR in roles) {
                        score += 9
                        reason = "مناسبة للدفاع الجوي"
                    }
                }

                ThreatType.RANGED -> {
                    if (
                        CardRole.TANK_KILLER in roles ||
                        CardRole.SPELL in roles
                    ) {
                        score += 5
                        reason = "قد تساعد في التعامل مع وحدة بعيدة"
                    }
                }

                ThreatType.BUILDING_TARGET -> {
                    if (
                        CardRole.TANK_KILLER in roles ||
                        CardRole.DEFENSE in roles
                    ) {
                        score += 7
                        reason = "مناسبة لحماية الأبراج"
                    }
                }

                ThreatType.FAST_ATTACKER -> {
                    if (
                        CardRole.SWARM in roles ||
                        CardRole.DEFENSE in roles
                    ) {
                        score += 7
                        reason = "مناسبة لإيقاف هجوم سريع"
                    }
                }
            }

            placement = if (threat.nearTower) {
                Placement.DEFENSIVE_NEAR_TOWER
            } else {
                Placement.DEFENSIVE_CENTER
            }

            if (threat.nearTower) score += 3
        }

        if (
            state.towerUnderAttack &&
            CardRole.DEFENSE in roles
        ) {
            score += 5
            reason = "الأولوية لحماية البرج"
            placement = Placement.DEFENSIVE_CENTER
        }

        if (
            state.enemyTowerExposed &&
            CardRole.WIN_CONDITION in roles &&
            threats.isEmpty()
        ) {
            score += 7
            reason = "فرصة ضغط هجومي"
            placement = Placement.ATTACK_LANE
        }

        if (
            threats.isEmpty() &&
            CardRole.SUPPORT in roles
        ) {
            score += 2
            reason = "يمكن تجهيز دعم للهجمة القادمة"
            placement = Placement.SUPPORT_BEHIND_TOWER
        }

        if (
            CardRole.BIG_SPELL in roles &&
            threats.size >= 2
        ) {
            score += 3
            reason = "قد تكون مفيدة ضد عدة وحدات"
            placement = Placement.SPELL_ON_ENEMY
        }

        val remainingElixir = state.elixir - card.elixir

        if (remainingElixir < 2) {
            score -= 2
        }

        if (state.doubleElixir && card.elixir >= 4) {
            score += 1
        }

        val confidence = when {
            threats.isEmpty() -> 35
            score >= 10 -> 85
            score >= 7 -> 70
            score >= 4 -> 55
            else -> 30
        }

        return Evaluation(
            score = score,
            reason = reason,
            placement = placement,
            confidence = confidence
        )
    }
}
