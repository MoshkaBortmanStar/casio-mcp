package bortman.co.casiomcp.dto

data class DailyTrendItemDto(
    val reportDate: String,
    val steps: Int,
    val stepGoal: Int,
    val caloriesKcal: Int,
    val restingHrBpm: Int?,
    val hrAvgBpm: Int?,
    val cardioLoad: Int?,
    val cardioLoadStatus: String?,
    val sleepDurationMinutes: Int?,
    val sleepScore: Int?,
    val rechargeStatus: String?,
    val ansCharge: Double?,
    val hrAvgSleepBpm: Int?,
    val hrvRmssdMs: Int?,
)

data class HealthTrendAveragesDto(
    val avgSteps: Double?,
    val avgCaloriesKcal: Double?,
    val avgRestingHrBpm: Double?,
    val avgSleepHrBpm: Double?,
    val avgHrvRmssdMs: Double?,
    val avgSleepDurationMinutes: Double?,
    val avgSleepScore: Double?,
    val avgAnsCharge: Double?,
    val avgCardioLoad: Double?,
)

data class HealthTrendsDto(
    val fromDate: String,
    val toDate: String,
    val daysCount: Int,
    val averages: HealthTrendAveragesDto,
    val days: List<DailyTrendItemDto>,
)
