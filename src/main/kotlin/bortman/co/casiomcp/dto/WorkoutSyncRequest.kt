package bortman.co.casiomcp.dto

import jakarta.validation.Valid
import jakarta.validation.constraints.Max
import jakarta.validation.constraints.Min
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Pattern

data class WorkoutSyncRequest(
    val workoutUid: String? = null,
    @field:NotBlank(message = "workoutDate must not be blank")
    @field:Pattern(regexp = "^\\d{4}-\\d{2}-\\d{2}$", message = "workoutDate must be YYYY-MM-DD")
    val workoutDate: String,
    @field:NotBlank(message = "startTime must not be blank")
    val startTime: String,
    val endTime: String? = null,
    @field:NotBlank(message = "sportType must not be blank")
    val sportType: String,
    @field:NotBlank(message = "title must not be blank")
    val title: String,
    @field:Min(0)
    val durationSeconds: Int,
    @field:Min(0)
    val caloriesKcal: Int,
    @field:Min(0)
    val distanceMeters: Int? = null,
    @field:Min(0)
    val avgPaceSecPerKm: Int? = null,
    @field:Min(0)
    val avgCadenceSpm: Int? = null,
    @field:Min(0)
    val steps: Int? = null,
    @field:Min(25)
    @field:Max(250)
    val hrMinBpm: Int? = null,
    @field:Min(25)
    @field:Max(250)
    val hrAvgBpm: Int? = null,
    @field:Min(25)
    @field:Max(250)
    val hrMaxBpm: Int? = null,
    @field:Min(0)
    val cardioLoad: Int? = null,
    val cardioLoadStatus: String? = null,
    @field:Min(0)
    @field:Max(100)
    val carbsPct: Int? = null,
    @field:Min(0)
    @field:Max(100)
    val fatPct: Int? = null,
    @field:Min(0)
    @field:Max(100)
    val proteinPct: Int? = null,
    @field:Valid
    val hrZones: List<WorkoutHrZoneDto> = emptyList(),
    @field:Valid
    val hrTimeline: List<WorkoutHrPointDto> = emptyList(),
    @field:Valid
    val laps: List<WorkoutLapDto> = emptyList(),
    val rawHeaderBase64: String? = null,
)

data class WorkoutHrZoneDto(
    @field:Min(1)
    @field:Max(5)
    val zone: Int,
    val label: String? = null,
    @field:Min(25)
    @field:Max(250)
    val minBpm: Int? = null,
    @field:Min(25)
    @field:Max(250)
    val maxBpm: Int? = null,
    @field:Min(0)
    val durationSeconds: Int,
    @field:Min(0)
    @field:Max(100)
    val percentage: Int? = null,
)

data class WorkoutHrPointDto(
    @field:Min(0)
    val offsetSeconds: Int,
    @field:Min(25)
    @field:Max(250)
    val bpm: Int,
)

data class WorkoutLapDto(
    @field:Min(1)
    val lapNumber: Int,
    @field:Min(0)
    val durationSeconds: Int,
    @field:Min(0)
    val distanceMeters: Int? = null,
    @field:Min(0)
    val avgPaceSecPerKm: Int? = null,
    @field:Min(25)
    @field:Max(250)
    val avgHrBpm: Int? = null,
    @field:Min(25)
    @field:Max(250)
    val maxHrBpm: Int? = null,
    @field:Min(0)
    val caloriesKcal: Int? = null,
)
