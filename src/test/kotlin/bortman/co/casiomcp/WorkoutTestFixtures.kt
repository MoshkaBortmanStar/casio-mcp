package bortman.co.casiomcp

import bortman.co.casiomcp.dto.WorkoutHrPointDto
import bortman.co.casiomcp.dto.WorkoutHrZoneDto
import bortman.co.casiomcp.dto.WorkoutLapDto
import bortman.co.casiomcp.dto.WorkoutSyncRequest
import java.nio.charset.StandardCharsets
import java.util.Base64

object WorkoutTestFixtures {
    const val GYM_BENCH_PRESS_WORKOUT_UID = "DW-H5600-1_2026-12-10T18:00:00+03:00"
    const val EVENING_5K_RUNNING_WORKOUT_UID = "DW-H5600-1_2026-12-12T17:15:00+03:00"
    const val MORNING_BRISK_WALKING_WORKOUT_UID = "DW-H5600-1_2026-12-12T08:00:00+03:00"
    const val UNKNOWN_WORKOUT_UID = "DW-H5600-1_2025-01-01T00:00:00+03:00"

    val GYM_HEADER_BASE64: String =
        Base64.getEncoder().encodeToString("casio-gym-header-2026-12-10".toByteArray(StandardCharsets.UTF_8))

    val RUNNING_HEADER_BASE64: String =
        Base64.getEncoder().encodeToString("casio-running-header-2026-12-12".toByteArray(StandardCharsets.UTF_8))

    val GYM_BENCH_PRESS_WORKOUT_REQUEST = WorkoutSyncRequest(
        workoutUid = GYM_BENCH_PRESS_WORKOUT_UID,
        workoutDate = LifelogTestFixtures.PRIMARY_REPORT_DATE,
        startTime = "2026-12-10T18:00:00+03:00",
        endTime = "2026-12-10T18:45:00+03:00",
        sportType = "GYM_WORKOUT",
        title = "Bench Press & Upper Body",
        durationSeconds = 2700,
        caloriesKcal = 385,
        distanceMeters = null,
        avgPaceSecPerKm = null,
        avgCadenceSpm = null,
        steps = 640,
        hrMinBpm = 88,
        hrAvgBpm = 128,
        hrMaxBpm = 164,
        cardioLoad = 48,
        cardioLoadStatus = "PRODUCTIVE",
        carbsPct = 52,
        fatPct = 43,
        proteinPct = 5,
        hrZones = listOf(
            WorkoutHrZoneDto(zone = 1, label = "Very Light", minBpm = 95, maxBpm = 113, durationSeconds = 480, percentage = 18),
            WorkoutHrZoneDto(zone = 2, label = "Light", minBpm = 114, maxBpm = 132, durationSeconds = 960, percentage = 36),
            WorkoutHrZoneDto(zone = 3, label = "Moderate", minBpm = 133, maxBpm = 151, durationSeconds = 840, percentage = 31),
            WorkoutHrZoneDto(zone = 4, label = "Hard", minBpm = 152, maxBpm = 170, durationSeconds = 360, percentage = 13),
            WorkoutHrZoneDto(zone = 5, label = "Maximum", minBpm = 171, maxBpm = 190, durationSeconds = 60, percentage = 2),
        ),
        hrTimeline = listOf(
            WorkoutHrPointDto(offsetSeconds = 0, bpm = 90),
            WorkoutHrPointDto(offsetSeconds = 10, bpm = 102),
            WorkoutHrPointDto(offsetSeconds = 20, bpm = 114),
            WorkoutHrPointDto(offsetSeconds = 30, bpm = 136),
            WorkoutHrPointDto(offsetSeconds = 45, bpm = 148),
            WorkoutHrPointDto(offsetSeconds = 60, bpm = 164),
            WorkoutHrPointDto(offsetSeconds = 75, bpm = 142),
        ),
        laps = listOf(
            WorkoutLapDto(lapNumber = 1, durationSeconds = 600, avgHrBpm = 118, maxHrBpm = 142, caloriesKcal = 80),
            WorkoutLapDto(lapNumber = 2, durationSeconds = 720, avgHrBpm = 134, maxHrBpm = 164, caloriesKcal = 115),
            WorkoutLapDto(lapNumber = 3, durationSeconds = 780, avgHrBpm = 132, maxHrBpm = 158, caloriesKcal = 110),
            WorkoutLapDto(lapNumber = 4, durationSeconds = 600, avgHrBpm = 124, maxHrBpm = 146, caloriesKcal = 80),
        ),
        rawHeaderBase64 = GYM_HEADER_BASE64,
    )

    val GYM_BENCH_PRESS_UPDATED_WORKOUT_REQUEST = GYM_BENCH_PRESS_WORKOUT_REQUEST.copy(
        title = "Bench Press & Upper Body (Updated)",
        caloriesKcal = 415,
        cardioLoad = 54,
    )

    val EVENING_5K_RUNNING_WORKOUT_REQUEST = WorkoutSyncRequest(
        workoutUid = EVENING_5K_RUNNING_WORKOUT_UID,
        workoutDate = LifelogTestFixtures.SECONDARY_REPORT_DATE,
        startTime = "2026-12-12T17:15:00+03:00",
        endTime = "2026-12-12T17:40:20+03:00",
        sportType = "RUNNING",
        title = "Evening 5K Run",
        durationSeconds = 1520,
        caloriesKcal = 465,
        distanceMeters = 5020,
        avgPaceSecPerKm = 303,
        avgCadenceSpm = 172,
        steps = 4350,
        hrMinBpm = 112,
        hrAvgBpm = 158,
        hrMaxBpm = 179,
        cardioLoad = 72,
        cardioLoadStatus = "PRODUCTIVE",
        carbsPct = 64,
        fatPct = 32,
        proteinPct = 4,
        hrZones = listOf(
            WorkoutHrZoneDto(zone = 1, label = "Very Light", minBpm = 95, maxBpm = 113, durationSeconds = 60, percentage = 4),
            WorkoutHrZoneDto(zone = 2, label = "Light", minBpm = 114, maxBpm = 132, durationSeconds = 180, percentage = 12),
            WorkoutHrZoneDto(zone = 3, label = "Moderate", minBpm = 133, maxBpm = 151, durationSeconds = 360, percentage = 24),
            WorkoutHrZoneDto(zone = 4, label = "Hard", minBpm = 152, maxBpm = 170, durationSeconds = 740, percentage = 48),
            WorkoutHrZoneDto(zone = 5, label = "Maximum", minBpm = 171, maxBpm = 190, durationSeconds = 180, percentage = 12),
        ),
        hrTimeline = listOf(
            WorkoutHrPointDto(offsetSeconds = 0, bpm = 112),
            WorkoutHrPointDto(offsetSeconds = 15, bpm = 138),
            WorkoutHrPointDto(offsetSeconds = 30, bpm = 156),
            WorkoutHrPointDto(offsetSeconds = 45, bpm = 164),
            WorkoutHrPointDto(offsetSeconds = 60, bpm = 174),
            WorkoutHrPointDto(offsetSeconds = 75, bpm = 179),
        ),
        laps = listOf(
            WorkoutLapDto(lapNumber = 1, durationSeconds = 310, distanceMeters = 1000, avgPaceSecPerKm = 310, avgHrBpm = 144, maxHrBpm = 156, caloriesKcal = 90),
            WorkoutLapDto(lapNumber = 2, durationSeconds = 305, distanceMeters = 1000, avgPaceSecPerKm = 305, avgHrBpm = 155, maxHrBpm = 163, caloriesKcal = 92),
            WorkoutLapDto(lapNumber = 3, durationSeconds = 302, distanceMeters = 1000, avgPaceSecPerKm = 302, avgHrBpm = 160, maxHrBpm = 168, caloriesKcal = 94),
            WorkoutLapDto(lapNumber = 4, durationSeconds = 300, distanceMeters = 1000, avgPaceSecPerKm = 300, avgHrBpm = 164, maxHrBpm = 172, caloriesKcal = 95),
            WorkoutLapDto(lapNumber = 5, durationSeconds = 303, distanceMeters = 1020, avgPaceSecPerKm = 297, avgHrBpm = 169, maxHrBpm = 179, caloriesKcal = 94),
        ),
        rawHeaderBase64 = RUNNING_HEADER_BASE64,
    )

    val MORNING_BRISK_WALKING_WORKOUT_REQUEST = WorkoutSyncRequest(
        workoutUid = MORNING_BRISK_WALKING_WORKOUT_UID,
        workoutDate = LifelogTestFixtures.SECONDARY_REPORT_DATE,
        startTime = "2026-12-12T08:00:00+03:00",
        endTime = "2026-12-12T08:30:00+03:00",
        sportType = "WALKING",
        title = "Morning Brisk Walk",
        durationSeconds = 1800,
        caloriesKcal = 175,
        distanceMeters = 2600,
        avgPaceSecPerKm = 692,
        avgCadenceSpm = 116,
        steps = 3450,
        hrMinBpm = 84,
        hrAvgBpm = 106,
        hrMaxBpm = 122,
        cardioLoad = 18,
        cardioLoadStatus = "MAINTAINING",
        carbsPct = 35,
        fatPct = 61,
        proteinPct = 4,
        hrZones = listOf(
            WorkoutHrZoneDto(zone = 1, label = "Very Light", minBpm = 95, maxBpm = 113, durationSeconds = 1320, percentage = 73),
            WorkoutHrZoneDto(zone = 2, label = "Light", minBpm = 114, maxBpm = 132, durationSeconds = 480, percentage = 27),
        ),
        hrTimeline = listOf(
            WorkoutHrPointDto(offsetSeconds = 0, bpm = 84),
            WorkoutHrPointDto(offsetSeconds = 30, bpm = 108),
            WorkoutHrPointDto(offsetSeconds = 60, bpm = 122),
        ),
        laps = listOf(
            WorkoutLapDto(lapNumber = 1, durationSeconds = 900, distanceMeters = 1300, avgPaceSecPerKm = 692, avgHrBpm = 104, maxHrBpm = 118, caloriesKcal = 85),
            WorkoutLapDto(lapNumber = 2, durationSeconds = 900, distanceMeters = 1300, avgPaceSecPerKm = 692, avgHrBpm = 108, maxHrBpm = 122, caloriesKcal = 90),
        ),
    )
}
