package bortman.co.casiomcp.dto

data class DailyHealthSummaryDto(
    val reportDate: String,
    val steps: Int,
    val stepGoal: Int,
    val distanceMeters: Int?,
    val caloriesKcal: Int,
    val activeCaloriesKcal: Int?,
    val hrMinBpm: Int?,
    val hrAvgBpm: Int?,
    val hrMaxBpm: Int?,
    val restingHrBpm: Int?,
    val cardioLoad: Int?,
    val cardioLoadStatus: String?,
    val hourlySteps: List<Int>,
    val activityZones: List<ActivityZoneDto>,
    val heartRateSampleCount: Int,
    val sleep: SleepSessionDto?,
    val recovery: NightlyRecoveryDto?,
    val workouts: List<WorkoutSummaryDto> = emptyList(),
    val updatedAt: String,
)
