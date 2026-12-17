package com.example.hydration.domain

import kotlin.math.roundToInt

data class HydrationProgress(
    val targetMl: Int,
    val loggedMl: Int,
    val remainingMl: Int,
    val percent: Int,
    val exceeded: Boolean
) {
    companion object {
        fun compute(targetMl: Int, loggedMl: Int): HydrationProgress {
            val safeTarget = targetMl.coerceAtLeast(0)
            val safeLogged = loggedMl.coerceAtLeast(0)
            val remainingMl = (safeTarget - safeLogged).coerceAtLeast(0)
            val exceeded = safeTarget > 0 && safeLogged > safeTarget
            val percent = if (safeTarget <= 0) {
                0
            } else {
                ((safeLogged.toDouble() * 100.0) / safeTarget.toDouble())
                    .roundToInt()
                    .coerceIn(0, 100)
            }
            return HydrationProgress(
                targetMl = safeTarget,
                loggedMl = safeLogged,
                remainingMl = remainingMl,
                percent = percent,
                exceeded = exceeded
            )
        }
    }
}
