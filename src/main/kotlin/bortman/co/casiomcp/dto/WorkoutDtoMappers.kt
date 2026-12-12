package bortman.co.casiomcp.dto

import bortman.co.casiomcp.entity.WorkoutSessionEntity
import tools.jackson.databind.ObjectMapper
import tools.jackson.module.kotlin.readValue
import kotlin.math.round

fun WorkoutSessionEntity.toSummaryDto(objectMapper: ObjectMapper): WorkoutSummaryDto {
    val hrZones = objectMapper.readValue<List<WorkoutHrZoneDto>>(hrZonesJson)
    val laps = objectMapper.readValue<List<WorkoutLapDto>>(lapsJson)
    return WorkoutSummaryDto(
        workoutUid = workoutUid,
        workoutDate = workoutDate,
        startTime = startTime,
        endTime = endTime,
        sportType = sportType,
        title = title,
        durationSeconds = durationSeconds,
        caloriesKcal = caloriesKcal,
        distanceMeters = distanceMeters,
        avgPaceSecPerKm = avgPaceSecPerKm,
        avgCadenceSpm = avgCadenceSpm,
        steps = steps,
        hrMinBpm = hrMinBpm,
        hrAvgBpm = hrAvgBpm,
        hrMaxBpm = hrMaxBpm,
        cardioLoad = cardioLoad,
        cardioLoadStatus = cardioLoadStatus,
        carbsPct = carbsPct,
        fatPct = fatPct,
        proteinPct = proteinPct,
        hrZones = hrZones,
        lapCount = laps.size,
        updatedAt = updatedAt,
    )
}

fun WorkoutSessionEntity.toDetailDto(
    objectMapper: ObjectMapper,
    hrBucketSeconds: Int,
): WorkoutDetailDto {
    val effectiveBucketSeconds = hrBucketSeconds.coerceAtLeast(1)
    val hrZones = objectMapper.readValue<List<WorkoutHrZoneDto>>(hrZonesJson)
    val laps = objectMapper.readValue<List<WorkoutLapDto>>(lapsJson)
    val timeline = objectMapper.readValue<List<WorkoutHrPointDto>>(hrTimelineJson)
    val hrCurve = timeline
        .groupBy { point -> (point.offsetSeconds / effectiveBucketSeconds) * effectiveBucketSeconds }
        .toSortedMap()
        .map { (bucketStartOffset, points) ->
            val bpms = points.map { it.bpm }
            WorkoutHrBucketDto(
                offsetSeconds = bucketStartOffset,
                minBpm = bpms.min(),
                avgBpm = round(bpms.average() * 100.0) / 100.0,
                maxBpm = bpms.max(),
                sampleCount = bpms.size,
            )
        }

    return WorkoutDetailDto(
        workoutUid = workoutUid,
        workoutDate = workoutDate,
        startTime = startTime,
        endTime = endTime,
        sportType = sportType,
        title = title,
        durationSeconds = durationSeconds,
        caloriesKcal = caloriesKcal,
        distanceMeters = distanceMeters,
        avgPaceSecPerKm = avgPaceSecPerKm,
        avgCadenceSpm = avgCadenceSpm,
        steps = steps,
        hrMinBpm = hrMinBpm,
        hrAvgBpm = hrAvgBpm,
        hrMaxBpm = hrMaxBpm,
        cardioLoad = cardioLoad,
        cardioLoadStatus = cardioLoadStatus,
        carbsPct = carbsPct,
        fatPct = fatPct,
        proteinPct = proteinPct,
        hrZones = hrZones,
        laps = laps,
        hrBucketSeconds = effectiveBucketSeconds,
        hrSampleCount = timeline.size,
        hrCurve = hrCurve,
        updatedAt = updatedAt,
    )
}
