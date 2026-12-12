package bortman.co.casiomcp

import bortman.co.casiomcp.dto.ActivityZoneDto
import bortman.co.casiomcp.dto.HeartRateSampleDto
import bortman.co.casiomcp.dto.LifelogSyncRequest
import bortman.co.casiomcp.dto.NightlyRecoverySyncDto
import bortman.co.casiomcp.dto.SleepSegmentDto
import bortman.co.casiomcp.dto.SleepSessionSyncDto
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.util.Base64

object LifelogTestFixtures {
    const val VALID_PHONE_BEARER_TOKEN = "casio-phone-sync-secret-token-2026"
    const val INVALID_PHONE_BEARER_TOKEN = "wrong-phone-sync-secret-token"
    val VALID_PHONE_TOKEN_SHA256: String = sha256Hex(VALID_PHONE_BEARER_TOKEN)

    const val PRIMARY_REPORT_DATE = "2026-12-10"
    const val SECONDARY_REPORT_DATE = "2026-12-12"
    const val MISSING_REPORT_DATE = "2026-12-11"
    const val UNKNOWN_REPORT_DATE = "2025-01-01"
    const val WATCH_MODEL_DW_H5600 = "DW-H5600-1"

    val MORNING_RAW_DUMP_BASE64: String =
        Base64.getEncoder().encodeToString("casio-dw-h5600-morning-dump-2026-12-10".toByteArray(StandardCharsets.UTF_8))

    val EVENING_RAW_DUMP_BASE64: String =
        Base64.getEncoder().encodeToString("casio-dw-h5600-evening-dump-2026-12-10".toByteArray(StandardCharsets.UTF_8))

    val MORNING_SLEEP_AND_RECOVERY_PAYLOAD = LifelogSyncRequest(
        reportDate = PRIMARY_REPORT_DATE,
        capturedAt = "2026-12-10T08:15:00+03:00",
        timezoneOffsetMinutes = 180,
        watchModel = WATCH_MODEL_DW_H5600,
        rawBase64 = MORNING_RAW_DUMP_BASE64,
        steps = 1420,
        stepGoal = 10000,
        distanceMeters = 1050,
        caloriesKcal = 680,
        activeCaloriesKcal = 110,
        hrMinBpm = 52,
        hrAvgBpm = 64,
        hrMaxBpm = 94,
        restingHrBpm = 54,
        cardioLoad = 42.0,
        cardioLoadStatus = "MAINTAINING",
        hourlySteps = listOf(
            0, 0, 0, 0, 0, 0, 0, 420,
            1000, 0, 0, 0, 0, 0, 0, 0,
            0, 0, 0, 0, 0, 0, 0, 0,
        ),
        activityZones = listOf(
            ActivityZoneDto(zoneIndex = 0, label = "High intensity", durationSeconds = 0, steps = 0),
            ActivityZoneDto(zoneIndex = 1, label = "Moderate walking", durationSeconds = 900, steps = 1100),
            ActivityZoneDto(zoneIndex = 2, label = "Running / cardio", durationSeconds = 0, steps = 0),
            ActivityZoneDto(zoneIndex = 3, label = "Cycling / other", durationSeconds = 0, steps = 0),
            ActivityZoneDto(zoneIndex = 4, label = "Light activity", durationSeconds = 600, steps = 320),
            ActivityZoneDto(zoneIndex = 5, label = "Rest / wearing", durationSeconds = 1800, steps = 0),
            ActivityZoneDto(zoneIndex = 6, label = "Sleep / non-wear", durationSeconds = 27000, steps = 0),
        ),
        heartRateSamples = listOf(
            HeartRateSampleDto(sampleTime = "2026-12-10T07:02:00+03:00", bpm = 56),
            HeartRateSampleDto(sampleTime = "2026-12-10T07:08:00+03:00", bpm = 62),
            HeartRateSampleDto(sampleTime = "2026-12-10T07:14:00+03:00", bpm = 68),
            HeartRateSampleDto(sampleTime = "2026-12-10T08:02:00+03:00", bpm = 86),
        ),
        sleep = SleepSessionSyncDto(
            sleepStart = "2026-12-09T23:15:00+03:00",
            sleepEnd = "2026-12-10T06:45:00+03:00",
            durationMinutes = 450,
            sleepScore = 84,
            deepMinutes = 98,
            lightMinutes = 232,
            remMinutes = 104,
            awakeMinutes = 16,
            segments = listOf(
                SleepSegmentDto(stage = "LIGHT", startOffsetSeconds = 0, durationSeconds = 1800),
                SleepSegmentDto(stage = "DEEP", startOffsetSeconds = 1800, durationSeconds = 5880),
                SleepSegmentDto(stage = "REM", startOffsetSeconds = 7680, durationSeconds = 6240),
                SleepSegmentDto(stage = "AWAKE", startOffsetSeconds = 13920, durationSeconds = 960),
                SleepSegmentDto(stage = "LIGHT", startOffsetSeconds = 14880, durationSeconds = 12120),
            ),
        ),
        recovery = NightlyRecoverySyncDto(
            rechargeStatus = "GOOD",
            rechargeScore = 78,
            ansCharge = 4.2,
            ansStatus = "ABOVE_NORMAL",
            sleepCharge = 84,
            hrAvgSleepBpm = 53,
            hrvRmssdMs = 68,
            breathingRatePerMin = 13.6,
        ),
    )

    val EVENING_ACTIVITY_UPDATE_PAYLOAD = LifelogSyncRequest(
        reportDate = PRIMARY_REPORT_DATE,
        capturedAt = "2026-12-10T21:40:00+03:00",
        timezoneOffsetMinutes = 180,
        watchModel = WATCH_MODEL_DW_H5600,
        rawBase64 = EVENING_RAW_DUMP_BASE64,
        steps = 9850,
        stepGoal = 0,
        distanceMeters = 7420,
        caloriesKcal = 2340,
        activeCaloriesKcal = 690,
        hrMinBpm = 58,
        hrAvgBpm = 78,
        hrMaxBpm = 148,
        restingHrBpm = null,
        cardioLoad = 67.0,
        cardioLoadStatus = "PRODUCTIVE",
        hourlySteps = listOf(
            0, 0, 0, 0, 0, 0, 0, 200,
            1000, 850, 620, 410, 1200, 950, 300, 480,
            720, 1520, 1180, 420, 200, 0, 0, 0,
        ),
        activityZones = listOf(
            ActivityZoneDto(zoneIndex = 0, label = "High intensity", durationSeconds = 1200, steps = 2100),
            ActivityZoneDto(zoneIndex = 1, label = "Moderate walking", durationSeconds = 4200, steps = 5100),
            ActivityZoneDto(zoneIndex = 2, label = "Running / cardio", durationSeconds = 1500, steps = 1850),
            ActivityZoneDto(zoneIndex = 3, label = "Cycling / other", durationSeconds = 0, steps = 0),
            ActivityZoneDto(zoneIndex = 4, label = "Light activity", durationSeconds = 3600, steps = 800),
            ActivityZoneDto(zoneIndex = 5, label = "Rest / wearing", durationSeconds = 21600, steps = 0),
            ActivityZoneDto(zoneIndex = 6, label = "Sleep / non-wear", durationSeconds = 27000, steps = 0),
        ),
        heartRateSamples = listOf(
            HeartRateSampleDto(sampleTime = "2026-12-10T18:02:00+03:00", bpm = 132),
            HeartRateSampleDto(sampleTime = "2026-12-10T18:10:00+03:00", bpm = 148),
            HeartRateSampleDto(sampleTime = "2026-12-10T18:22:00+03:00", bpm = 114),
        ),
        sleep = null,
        recovery = null,
    )

    val SECONDARY_DAY_FULL_PAYLOAD = LifelogSyncRequest(
        reportDate = SECONDARY_REPORT_DATE,
        capturedAt = "2026-12-12T20:15:00+03:00",
        timezoneOffsetMinutes = 180,
        watchModel = WATCH_MODEL_DW_H5600,
        rawBase64 = null,
        steps = 11450,
        stepGoal = 10000,
        distanceMeters = 8600,
        caloriesKcal = 2580,
        activeCaloriesKcal = 820,
        hrMinBpm = 50,
        hrAvgBpm = 74,
        hrMaxBpm = 162,
        restingHrBpm = 52,
        cardioLoad = 75.0,
        cardioLoadStatus = "PRODUCTIVE",
        hourlySteps = listOf(
            0, 0, 0, 0, 0, 0, 0, 650,
            1350, 900, 700, 500, 1400, 1100, 600, 550,
            900, 1600, 1200, 0, 0, 0, 0, 0,
        ),
        activityZones = listOf(
            ActivityZoneDto(zoneIndex = 0, label = "High intensity", durationSeconds = 1800, steps = 2900),
            ActivityZoneDto(zoneIndex = 1, label = "Moderate walking", durationSeconds = 4800, steps = 5800),
            ActivityZoneDto(zoneIndex = 2, label = "Running / cardio", durationSeconds = 1800, steps = 2100),
            ActivityZoneDto(zoneIndex = 3, label = "Cycling / other", durationSeconds = 0, steps = 0),
            ActivityZoneDto(zoneIndex = 4, label = "Light activity", durationSeconds = 3200, steps = 650),
            ActivityZoneDto(zoneIndex = 5, label = "Rest / wearing", durationSeconds = 20000, steps = 0),
            ActivityZoneDto(zoneIndex = 6, label = "Sleep / non-wear", durationSeconds = 28200, steps = 0),
        ),
        heartRateSamples = listOf(
            HeartRateSampleDto(sampleTime = "2026-12-12T08:04:00+03:00", bpm = 60),
            HeartRateSampleDto(sampleTime = "2026-12-12T08:12:00+03:00", bpm = 72),
            HeartRateSampleDto(sampleTime = "2026-12-12T17:30:00+03:00", bpm = 156),
            HeartRateSampleDto(sampleTime = "2026-12-12T17:40:00+03:00", bpm = 162),
        ),
        sleep = SleepSessionSyncDto(
            sleepStart = "2026-12-11T23:00:00+03:00",
            sleepEnd = "2026-12-12T06:50:00+03:00",
            durationMinutes = 470,
            sleepScore = 88,
            deepMinutes = 112,
            lightMinutes = 236,
            remMinutes = 110,
            awakeMinutes = 12,
            segments = listOf(
                SleepSegmentDto(stage = "LIGHT", startOffsetSeconds = 0, durationSeconds = 1500),
                SleepSegmentDto(stage = "DEEP", startOffsetSeconds = 1500, durationSeconds = 6720),
                SleepSegmentDto(stage = "REM", startOffsetSeconds = 8220, durationSeconds = 6600),
            ),
        ),
        recovery = NightlyRecoverySyncDto(
            rechargeStatus = "VERY_GOOD",
            rechargeScore = 86,
            ansCharge = 5.4,
            ansStatus = "EXCELLENT",
            sleepCharge = 88,
            hrAvgSleepBpm = 51,
            hrvRmssdMs = 76,
            breathingRatePerMin = 13.2,
        ),
    )

    private fun sha256Hex(value: String): String =
        MessageDigest.getInstance("SHA-256")
            .digest(value.toByteArray(StandardCharsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
}
