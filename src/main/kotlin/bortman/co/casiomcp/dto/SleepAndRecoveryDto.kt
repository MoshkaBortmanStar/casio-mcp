package bortman.co.casiomcp.dto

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

data class SleepAndRecoveryDto(
    val reportDate: String,
    val sleep: SleepSessionDto?,
    val recovery: NightlyRecoveryDto?,
)
