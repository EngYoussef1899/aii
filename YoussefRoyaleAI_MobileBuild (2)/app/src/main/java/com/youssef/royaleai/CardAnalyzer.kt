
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

    fun analyze(state: GameSnapshot): CardSuggestion? {

        if (state.hand.isEmpty()) return null
        if (state.elixir !in 0..10) return null

        val validCards = state.hand.filter {
            it.elixir in 1..10 &&
            it.elixir <= state.elixir
        }

        if (validCards.isEmpty()) return null

        val urgentThreats = state.threats.filter {
            it.danger >= 6 || it.nearTower
        }

        val scored = validCards.map { card ->
            card to evaluate(card, state, urgentThreats)
        }

        val best = scored.maxByOrNull {
            it.second.score
        } ?: return null

        if (best.second.score < 2) return null

        return CardSuggestion(
            cardName = best.first.name,
            reason = best.second.reason,
            placement = best.second.placement,
            confidence = best.second.confidence
        )
    }

    private data class Evaluation(
        val score: Int,
        val reason: String,
        val placement: Placement,
        val confidence: Int
    )

    private fun evaluate(
        card: GameCard,
        state: GameSnapshot,
        threats: List<EnemyThreat>
    ): Evaluation {

        var score = 0
        var reason = ""
        var placement = Placement.UNKNOWN

        val roles = card.roles

        if (threats.isNotEmpty()) {

            val mostDangerous = threats.maxByOrNull {
                it.danger
            }!!

            when (mostDangerous.type) {

                ThreatType.TANK -> {
                    if (CardRole.TANK_KILLER in roles) {
                        score += 9
                        reason = "مناسبة لمواجهة وحدة ثقيلة"
                    }

                    if (CardRole.BUILDING in roles) {
                        score += 5
                        reason = "يمكن استخدامها لتشتيت الوحدة"
                    }
                }

                ThreatType.SWARM -> {
                    if (CardRole.SPLASH in roles) {
                        score += 9
                        reason = "مناسبة لمواجهة مجموعة وحدات"
                    }

                    if (CardRole.SMALL_SPELL in roles) {
                        score += 7
                        reason = "مناسبة للتعامل مع الوحدات المتجمعة"
                    }
                }

                ThreatType.AIR -> {
                    if (CardRole.ANTI_AIR in roles ||
                        CardRole.AIR in roles
                    ) {
                        score += 9
                        reason = "مناسبة للدفاع الجوي"
                    }
                }

                ThreatType.RANGED -> {
                    if (CardRole.TANK_KILLER in roles ||
                        CardRole.SPELL in roles
                    ) {
                        score += 5
                        reason = "قد تساعد في التعامل مع وحدة بعيدة"
                    }
                }

                ThreatType.BUILDING_TARGET -> {
                    if (CardRole.TANK_KILLER in roles ||
                        CardRole.DEFENSE in roles
                    ) {
                        score += 7
                        reason = "مناسبة لحماية الأبراج"
                    }
                }

                ThreatType.FAST_ATTACKER -> {
                    if (CardRole.SWARM in roles ||
                        CardRole.DEFENSE in roles
                    ) {
                        score += 7
                        reason = "مناسبة لإيقاف هجوم سريع"
                    }
                }
            }

            if (mostDangerous.nearTower) {
                score += 3
                placement = Placement.DEFENSIVE_NEAR_TOWER
            } else {
                placement = Placement.DEFENSIVE_CENTER
            }
        }

        if (state.towerUnderAttack &&
            CardRole.DEFENSE in roles
        ) {
            score += 5
            reason = "الأولوية لحماية البرج"
            placement = Placement.DEFENSIVE_CENTER
        }

        if (state.enemyTowerExposed &&
            CardRole.WIN_CONDITION in roles &&
            threats.isEmpty()
        ) {
            score += 7
            reason = "فرصة ضغط هجومي على برج الخصم"
            placement = Placement.ATTACK_LANE
        }

        if (threats.isEmpty() &&
            CardRole.SUPPORT in roles
        ) {
            score += 2
            reason = "يمكن تجهيز دعم للهجمة القادمة"
            placement = Placement.SUPPORT_BEHIND_TOWER
        }

        if (CardRole.BIG_SPELL in roles &&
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

        if (reason.isEmpty()) {
            reason = "لا توجد معلومات كافية لتحديد أفضل استخدام"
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
