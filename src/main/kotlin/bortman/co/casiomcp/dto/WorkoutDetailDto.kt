package bortman.co.casiomcp.dto

data class WorkoutDetailDto(
    val workoutUid: String,
    val workoutDate: String,
    val startTime: String,
    val endTime: String?,
    val sportType: String,
    val title: String,
    val durationSeconds: Int,
    val caloriesKcal: Int,
    val distanceMeters: Int?,
    val avgPaceSecPerKm: Int?,
    val avgCadenceSpm: Int?,
    val steps: Int?,
    val hrMinBpm: Int?,
    val hrAvgBpm: Int?,
    val hrMaxBpm: Int?,
    val cardioLoad: Int?,
    val cardioLoadStatus: String?,
    val carbsPct: Int?,
    val fatPct: Int?,
    val proteinPct: Int?,
    val hrZones: List<WorkoutHrZoneDto>,
    val laps: List<WorkoutLapDto>,
    val hrBucketSeconds: Int,
    val hrSampleCount: Int,
    val hrCurve: List<WorkoutHrBucketDto>,
    val updatedAt: String,
)

data class WorkoutHrBucketDto(
    val offsetSeconds: Int,
    val minBpm: Int,
    val avgBpm: Double,
    val maxBpm: Int,
    val sampleCount: Int,
)
