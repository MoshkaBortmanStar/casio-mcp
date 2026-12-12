package bortman.co.casiomcp.model

data class SleepSessionDto(
    val reportDate: String,
    val sleepStart: String,
    val sleepEnd: String,
    val durationMinutes: Int,
    val sleepScore: Int?,
    val deepMinutes: Int,
    val lightMinutes: Int,
    val remMinutes: Int,
    val awakeMinutes: Int,
    val segments: List<SleepSegmentDto>,
    val updatedAt: String,
)

data class NightlyRecoveryDto(
    val reportDate: String,
    val rechargeStatus: String?,
    val rechargeScore: Int?,
    val ansCharge: Double?,
    val ansStatus: String?,
    val sleepCharge: Int?,
    val hrAvgSleepBpm: Int?,
    val hrvRmssdMs: Int?,
    val breathingRatePerMin: Double?,
    val updatedAt: String,
)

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
    val updatedAt: String,
)

data class SleepAndRecoveryDto(
    val reportDate: String,
    val sleep: SleepSessionDto?,
    val recovery: NightlyRecoveryDto?,
)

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

data class HeartRateBucketDto(
    val windowStart: String,
    val minBpm: Int,
    val avgBpm: Double,
    val maxBpm: Int,
    val sampleCount: Int,
)

data class HeartRateTimelineDto(
    val reportDate: String,
    val bucketMinutes: Int,
    val totalSamples: Int,
    val buckets: List<HeartRateBucketDto>,
)

data class SyncStatusDto(
    val totalStoredDays: Int,
    val earliestDate: String?,
    val latestDate: String?,
    val lastSyncAt: String?,
    val watchModel: String?,
    val missingDatesLast7Days: List<String>,
)
