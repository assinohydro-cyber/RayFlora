package com.example.domain

import com.example.data.model.PotEntity
import com.example.data.model.PotLifecycleStage
import com.example.data.model.PotScheduleEntity
import com.example.data.model.PotVisualState
import java.util.Calendar
import kotlin.math.roundToInt

data class PotStatusSummary(
    val visualState: PotVisualState,
    val nextDueSchedule: PotScheduleEntity?,
    val daysUntilDue: Int?
)

object StatusCalculator {
    private const val DAY_MS = 86_400_000L

    fun evaluatePot(
        pot: PotEntity,
        schedulesForPot: List<PotScheduleEntity>,
        nowMillis: Long = System.currentTimeMillis()
    ): PotStatusSummary {
        return when (pot.stage) {
            PotLifecycleStage.EMPTY -> PotStatusSummary(PotVisualState.EMPTY, null, null)
            PotLifecycleStage.SOIL_ONLY -> PotStatusSummary(PotVisualState.SOIL_ONLY, null, null)
            PotLifecycleStage.PLANTED -> {
                val earliest = schedulesForPot.minByOrNull { it.nextDueAtMillis }
                if (earliest == null) {
                    PotStatusSummary(PotVisualState.PLANTED_NORMAL, null, null)
                } else {
                    val daysDiff = calendarDaysBetween(nowMillis, earliest.nextDueAtMillis)
                    val state = when {
                        daysDiff <= 0 -> PotVisualState.PLANTED_RED_DUE
                        daysDiff in 1..2 -> PotVisualState.PLANTED_YELLOW_WARNING
                        else -> PotVisualState.PLANTED_NORMAL
                    }
                    PotStatusSummary(state, earliest, daysDiff)
                }
            }
        }
    }

    /**
     * Exact calendar-day delta so "2 days prior" matches calendar expectations cleanly
     * without off-by-one hour drift.
     */
    fun calendarDaysBetween(fromMillis: Long, toMillis: Long): Int {
        val calFrom = Calendar.getInstance().apply {
            timeInMillis = fromMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val calTo = Calendar.getInstance().apply {
            timeInMillis = toMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return ((calTo.timeInMillis - calFrom.timeInMillis).toDouble() / DAY_MS).roundToInt()
    }
}
