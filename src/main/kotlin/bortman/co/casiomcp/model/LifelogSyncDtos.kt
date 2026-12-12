package bortman.co.casiomcp.model

import jakarta.validation.Valid
import jakarta.validation.constraints.Max
import jakarta.validation.constraints.Min
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Pattern

data class LifelogSyncRequest(
    @field:NotBlank(message = "reportDate must not be blank")
    @field:Pattern(regexp = "^\\d{4}-\\d{2}-\\d{2}$", message = "reportDate must be YYYY-MM-DD")
    val reportDate: String,
    @field:NotBlank(message = "capturedAt must not be blank")
    val capturedAt: String,
    val timezoneOffsetMinutes: Int = 0,
    @field:NotBlank(message = "watchModel must not be blank")
    val watchModel: String = DEFAULT_WATCH_MODEL,
    val rawBase64: String? = null,
    @field:Min(0)
    val steps: Int = 0,
    @field:Min(0)
    val stepGoal: Int = 0,
    @field:Min(0)
    val distanceMeters: Int? = null,
    @field:Min(0)
    val caloriesKcal: Int = 0,
    @field:Min(0)
    val activeCaloriesKcal: Int? = null,
    @field:Min(25)
    @field:Max(250)
    val hrMinBpm: Int? = null,
    @field:Min(25)
    @field:Max(250)
    val hrAvgBpm: Int? = null,
    @field:Min(25)
    @field:Max(250)
    val hrMaxBpm: Int? = null,
    @field:Min(25)
    @field:Max(250)
    val restingHrBpm: Int? = null,
    @field:Min(0)
    val cardioLoad: Int? = null,
    val cardioLoadStatus: String? = null,
    val hourlySteps: List<Int> = emptyList(),
    @field:Valid
    val activityZones: List<ActivityZoneDto> = emptyList(),
    @field:Valid
    val heartRateSamples: List<HeartRateSampleDto> = emptyList(),
    @field:Valid
    val sleep: SleepSessionSyncDto? = null,
    @field:Valid
    val recovery: NightlyRecoverySyncDto? = null,
) {
    companion object {
        const val DEFAULT_WATCH_MODEL = "DW-H5600-1"
    }
}

data class ActivityZoneDto(
    @field:Min(0)
    @field:Max(6)
    val zoneIndex: Int,
    val label: String,
    @field:Min(0)
    val durationSeconds: Long,
    @field:Min(0)
    val steps: Int? = null,
)

data class HeartRateSampleDto(
    @field:NotBlank(message = "sampleTime must not be blank")
    val sampleTime: String,
    @field:Min(25)
    @field:Max(250)
    val bpm: Int,
)

data class SleepSegmentDto(
    @field:NotBlank
    val stage: String,
    @field:Min(0)
    val startOffsetSeconds: Long,
    @field:Min(0)
    val durationSeconds: Long,
)

data class SleepSessionSyncDto(
    @field:NotBlank
    val sleepStart: String,
    @field:NotBlank
    val sleepEnd: String,
    @field:Min(0)
    val durationMinutes: Int,
    @field:Min(0)
    @field:Max(100)
    val sleepScore: Int? = null,
    @field:Min(0)
    val deepMinutes: Int,
    @field:Min(0)
    val lightMinutes: Int,
    @field:Min(0)
    val remMinutes: Int,
    @field:Min(0)
    val awakeMinutes: Int,
    @field:Valid
    val segments: List<SleepSegmentDto> = emptyList(),
)

data class NightlyRecoverySyncDto(
    val rechargeStatus: String? = null,
    val rechargeScore: Int? = null,
    val ansCharge: Double? = null,
    val ansStatus: String? = null,
    val sleepCharge: Int? = null,
    @field:Min(25)
    @field:Max(250)
    val hrAvgSleepBpm: Int? = null,
    @field:Min(1)
    val hrvRmssdMs: Int? = null,
    val breathingRatePerMin: Double? = null,
)

data class LifelogSyncResponse(
    val reportDate: String,
    val dumpSha256: String,
    val deduplicated: Boolean,
    val steps: Int,
    val caloriesKcal: Int,
    val heartRateSamplesStored: Int,
    val hasSleep: Boolean,
    val hasRecovery: Boolean,
)

data class HealthCheckResponse(
    val status: String,
    val database: String,
    val storedDays: Int,
    val lastSyncAt: String?,
)

data class ApiErrorResponse(
    val error: String,
    val message: String,
)
