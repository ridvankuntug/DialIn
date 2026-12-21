package com.example.data

import com.example.data.model.Bean
import com.example.data.model.BrewLog
import java.util.concurrent.TimeUnit
import kotlin.math.ceil

data class MemberBrewStat(
    val userId: String,
    val displayName: String,
    val brewCount: Int,
    val totalDoseG: Double
)

data class BeanRunoutEstimate(
    val beanId: String,
    val beanName: String,
    val remainingG: Double,
    val estimatedDaysLeft: Int?
)

data class HouseholdStats(
    val totalBrews: Int,
    val totalDoseG: Double,
    val weeklyBrews: Int,
    val weeklyDoseG: Double,
    val monthlyBrews: Int,
    val monthlyDoseG: Double,
    val averageRating: Double,
    val topBeanName: String?,
    val topBeanAvgRating: Double,
    val memberStats: List<MemberBrewStat>,
    val beanRunouts: List<BeanRunoutEstimate>
)

object HouseholdStatsCalculator {

    private const val WEEK_MS = 7L * 24L * 60L * 60L * 1000L
    private const val MONTH_MS = 30L * 24L * 60L * 60L * 1000L

    fun calculate(
        brewLogs: List<BrewLog>,
        beans: List<Bean>,
        nowMillis: Long = System.currentTimeMillis()
    ): HouseholdStats {
        val totalBrews = brewLogs.size
        val totalDoseG = DialInEngine.roundTo2(brewLogs.sumOf { it.doseG })

        val weekCutoff = nowMillis - WEEK_MS
        val monthCutoff = nowMillis - MONTH_MS

        val weekLogs = brewLogs.filter { (it.createdAt?.toDate()?.time ?: 0L) >= weekCutoff }
        val monthLogs = brewLogs.filter { (it.createdAt?.toDate()?.time ?: 0L) >= monthCutoff }

        val avgRating = if (totalBrews > 0) {
            brewLogs.map { it.rating }.average()
        } else 0.0

        val beanById = beans.associateBy { it.id }

        val topBeanEntry = brewLogs
            .groupBy { it.beanId }
            .filterKeys { it in beanById }
            .mapValues { (_, logs) -> logs.map { it.rating }.average() to logs.size }
            .maxWithOrNull(
                compareBy<Map.Entry<String, Pair<Double, Int>>> { it.value.first }
                    .thenBy { it.value.second }
            )

        val memberStats = brewLogs
            .groupBy { it.userId }
            .map { (uid, logs) ->
                val name = logs.firstOrNull { it.brewerName.isNotBlank() }?.brewerName ?: "Barista"
                MemberBrewStat(
                    userId = uid,
                    displayName = name,
                    brewCount = logs.size,
                    totalDoseG = DialInEngine.roundTo2(logs.sumOf { it.doseG })
                )
            }
            .sortedByDescending { it.brewCount }

        val activeBeans = beans.filter { !it.isEmpty() }
        val beanRunouts = activeBeans.map { bean ->
            val daysLeft = estimateDaysLeftForBean(bean, brewLogs, nowMillis)
            BeanRunoutEstimate(
                beanId = bean.id,
                beanName = bean.name,
                remainingG = bean.remainingWeightG,
                estimatedDaysLeft = daysLeft
            )
        }.sortedWith(compareBy<BeanRunoutEstimate> { it.estimatedDaysLeft ?: Int.MAX_VALUE }.thenBy { it.remainingG })

        return HouseholdStats(
            totalBrews = totalBrews,
            totalDoseG = totalDoseG,
            weeklyBrews = weekLogs.size,
            weeklyDoseG = DialInEngine.roundTo2(weekLogs.sumOf { it.doseG }),
            monthlyBrews = monthLogs.size,
            monthlyDoseG = DialInEngine.roundTo2(monthLogs.sumOf { it.doseG }),
            averageRating = avgRating,
            topBeanName = topBeanEntry?.let { beanById[it.key]?.name },
            topBeanAvgRating = topBeanEntry?.value?.first ?: 0.0,
            memberStats = memberStats,
            beanRunouts = beanRunouts
        )
    }

    fun estimateDaysLeftForBean(
        bean: Bean,
        brewLogs: List<BrewLog>,
        nowMillis: Long = System.currentTimeMillis()
    ): Int? {
        if (bean.isEmpty()) return 0
        val cutoff = nowMillis - (14L * 24L * 60L * 60L * 1000L)
        val recent = brewLogs.filter {
            it.beanId == bean.id && (it.createdAt?.toDate()?.time ?: 0L) >= cutoff
        }
        val pool = if (recent.isNotEmpty()) recent else brewLogs.filter { it.beanId == bean.id }
        if (pool.isEmpty()) return null

        val oldestTs = pool.mapNotNull { it.createdAt?.toDate()?.time }.minOrNull() ?: return null
        val spanDays = TimeUnit.MILLISECONDS.toDays((nowMillis - oldestTs).coerceAtLeast(0L))
            .toDouble()
            .coerceIn(1.0, 30.0)
        val usedG = pool.sumOf { it.doseG }
        val dailyG = usedG / spanDays
        if (dailyG <= 0.1) return null
        return ceil(bean.remainingWeightG / dailyG).toInt().coerceAtLeast(1)
    }
}
