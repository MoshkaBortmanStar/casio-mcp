package bortman.co.casiomcp.dto

import bortman.co.casiomcp.entity.DailyActivityEntity
import bortman.co.casiomcp.entity.HeartRateSampleEntity
import bortman.co.casiomcp.entity.NightlyRecoveryEntity
import bortman.co.casiomcp.entity.SleepSessionEntity
import tools.jackson.databind.ObjectMapper
import tools.jackson.module.kotlin.readValue

fun DailyActivityEntity.toDailyHealthSummaryDto(
    objectMapper: ObjectMapper,
    heartRateSampleCount: Int,
    sleep: SleepSessionDto?,
    recovery: NightlyRecoveryDto?,
    workouts: List<WorkoutSummaryDto> = emptyList(),
): DailyHealthSummaryDto = DailyHealthSummaryDto(
    reportDate = reportDate,
    steps = steps,
    stepGoal = stepGoal,
    distanceMeters = distanceMeters,
    caloriesKcal = caloriesKcal,
    activeCaloriesKcal = activeCaloriesKcal,
    hrMinBpm = hrMinBpm,
    hrAvgBpm = hrAvgBpm,
    hrMaxBpm = hrMaxBpm,
    restingHrBpm = restingHrBpm,
    cardioLoad = cardioLoad,
    cardioLoadStatus = cardioLoadStatus,
    hourlySteps = objectMapper.readValue<List<Int>>(hourlyStepsJson),
    activityZones = objectMapper.readValue<List<ActivityZoneDto>>(activityZonesJson),
    heartRateSampleCount = heartRateSampleCount,
    sleep = sleep,
    recovery = recovery,
    workouts = workouts,
    updatedAt = updatedAt,
)

fun SleepSessionEntity.toDto(objectMapper: ObjectMapper): SleepSessionDto = SleepSessionDto(
    reportDate = reportDate,
    sleepStart = sleepStart,
    sleepEnd = sleepEnd,
    durationMinutes = durationMinutes,
    sleepScore = sleepScore,
    deepMinutes = deepMinutes,
    lightMinutes = lightMinutes,
    remMinutes = remMinutes,
    awakeMinutes = awakeMinutes,
    segments = objectMapper.readValue<List<SleepSegmentDto>>(segmentsJson),
    updatedAt = updatedAt,
)

fun NightlyRecoveryEntity.toDto(): NightlyRecoveryDto = NightlyRecoveryDto(
    reportDate = reportDate,
    rechargeStatus = rechargeStatus,
    rechargeScore = rechargeScore,
    ansCharge = ansCharge,
    ansStatus = ansStatus,
    sleepCharge = sleepCharge,
    hrAvgSleepBpm = hrAvgSleepBpm,
    hrvRmssdMs = hrvRmssdMs,
    breathingRatePerMin = breathingRatePerMin,
    updatedAt = updatedAt,
)

fun HeartRateSampleEntity.toDto(): HeartRateSampleDto = HeartRateSampleDto(
    sampleTime = id.sampleTime,
    bpm = bpm,
)
