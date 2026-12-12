package bortman.co.casiomcp.service

import bortman.co.casiomcp.dto.LifelogSyncRequest
import bortman.co.casiomcp.dto.WorkoutBatchSyncRequest
import bortman.co.casiomcp.dto.WorkoutHrPointDto
import bortman.co.casiomcp.dto.WorkoutSyncRequest
import bortman.co.casiomcp.dto.WorkoutSyncResponse
import bortman.co.casiomcp.entity.WorkoutSessionEntity
import bortman.co.casiomcp.repository.WorkoutSessionRepository
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import tools.jackson.databind.ObjectMapper
import java.time.Instant
import java.time.LocalDate
import java.util.Base64
import kotlin.math.roundToInt

@Service
class WorkoutIngestionService(
    private val workoutSessionRepository: WorkoutSessionRepository,
    private val objectMapper: ObjectMapper,
) {
    @Transactional
    fun syncWorkouts(request: WorkoutBatchSyncRequest): WorkoutSyncResponse {
        val nowIso = Instant.now().toString()
        var insertedCount = 0
        var updatedCount = 0
        val workoutUids = mutableListOf<String>()

        for (incoming in request.workouts) {
            val workoutDate = LocalDate.parse(incoming.workoutDate.trim()).toString()
            val startTime = incoming.startTime.trim()
            val endTime = incoming.endTime?.trim()?.takeIf { it.isNotEmpty() }
            val workoutUid = resolveWorkoutUid(incoming, startTime)
            val sportType = incoming.sportType.trim().uppercase()
            val title = incoming.title.trim()
            val validatedRawHeaderBase64 = validateOptionalBase64(incoming.rawHeaderBase64)

            val normalizedTimeline = normalizeTimeline(incoming.hrTimeline)
            val normalizedZones = incoming.hrZones.sortedBy { it.zone }
            val normalizedLaps = incoming.laps.sortedBy { it.lapNumber }

            val derivedHrMin = normalizedTimeline.minOfOrNull { it.bpm }
            val derivedHrAvg = if (normalizedTimeline.isEmpty()) {
                null
            } else {
                normalizedTimeline.map { it.bpm }.average().roundToInt()
            }
            val derivedHrMax = normalizedTimeline.maxOfOrNull { it.bpm }

            val existing = workoutSessionRepository.findByWorkoutUid(workoutUid)
            if (existing == null) {
                val entity = WorkoutSessionEntity(
                    workoutUid = workoutUid,
                    workoutDate = workoutDate,
                    startTime = startTime,
                    endTime = endTime,
                    sportType = sportType,
                    title = title,
                    durationSeconds = incoming.durationSeconds,
                    caloriesKcal = incoming.caloriesKcal,
                    distanceMeters = incoming.distanceMeters,
                    avgPaceSecPerKm = incoming.avgPaceSecPerKm,
                    avgCadenceSpm = incoming.avgCadenceSpm,
                    steps = incoming.steps,
                    hrMinBpm = incoming.hrMinBpm ?: derivedHrMin,
                    hrAvgBpm = incoming.hrAvgBpm ?: derivedHrAvg,
                    hrMaxBpm = incoming.hrMaxBpm ?: derivedHrMax,
                    cardioLoad = incoming.cardioLoad,
                    cardioLoadStatus = incoming.cardioLoadStatus?.trim()?.takeIf { it.isNotEmpty() },
                    carbsPct = incoming.carbsPct,
                    fatPct = incoming.fatPct,
                    proteinPct = incoming.proteinPct,
                    hrZonesJson = objectMapper.writeValueAsString(normalizedZones),
                    hrTimelineJson = objectMapper.writeValueAsString(normalizedTimeline),
                    lapsJson = objectMapper.writeValueAsString(normalizedLaps),
                    rawHeaderBase64 = validatedRawHeaderBase64,
                    updatedAt = nowIso,
                )
                workoutSessionRepository.saveAndFlush(entity)
                insertedCount += 1
            } else {
                existing.workoutDate = workoutDate
                existing.startTime = startTime
                existing.endTime = endTime ?: existing.endTime
                existing.sportType = sportType
                existing.title = title
                existing.durationSeconds = incoming.durationSeconds
                existing.caloriesKcal = incoming.caloriesKcal
                existing.distanceMeters = incoming.distanceMeters ?: existing.distanceMeters
                existing.avgPaceSecPerKm = incoming.avgPaceSecPerKm ?: existing.avgPaceSecPerKm
                existing.avgCadenceSpm = incoming.avgCadenceSpm ?: existing.avgCadenceSpm
                existing.steps = incoming.steps ?: existing.steps
                existing.hrMinBpm = incoming.hrMinBpm ?: derivedHrMin ?: existing.hrMinBpm
                existing.hrAvgBpm = incoming.hrAvgBpm ?: derivedHrAvg ?: existing.hrAvgBpm
                existing.hrMaxBpm = incoming.hrMaxBpm ?: derivedHrMax ?: existing.hrMaxBpm
                existing.cardioLoad = incoming.cardioLoad ?: existing.cardioLoad
                existing.cardioLoadStatus = incoming.cardioLoadStatus?.trim()?.takeIf { it.isNotEmpty() }
                    ?: existing.cardioLoadStatus
                existing.carbsPct = incoming.carbsPct ?: existing.carbsPct
                existing.fatPct = incoming.fatPct ?: existing.fatPct
                existing.proteinPct = incoming.proteinPct ?: existing.proteinPct
                if (normalizedZones.isNotEmpty()) {
                    existing.hrZonesJson = objectMapper.writeValueAsString(normalizedZones)
                }
                if (normalizedTimeline.isNotEmpty()) {
                    existing.hrTimelineJson = objectMapper.writeValueAsString(normalizedTimeline)
                }
                if (normalizedLaps.isNotEmpty()) {
                    existing.lapsJson = objectMapper.writeValueAsString(normalizedLaps)
                }
                if (validatedRawHeaderBase64 != null) {
                    existing.rawHeaderBase64 = validatedRawHeaderBase64
                }
                existing.updatedAt = nowIso
                workoutSessionRepository.saveAndFlush(existing)
                updatedCount += 1
            }

            workoutUids.add(workoutUid)
        }

        return WorkoutSyncResponse(
            receivedCount = request.workouts.size,
            insertedCount = insertedCount,
            updatedCount = updatedCount,
            workoutUids = workoutUids,
        )
    }

    private fun resolveWorkoutUid(incoming: WorkoutSyncRequest, startTime: String): String =
        incoming.workoutUid?.trim()?.takeIf { it.isNotEmpty() }
            ?: "${LifelogSyncRequest.DEFAULT_WATCH_MODEL}_$startTime"

    private fun normalizeTimeline(points: List<WorkoutHrPointDto>): List<WorkoutHrPointDto> =
        points
            .associateBy { it.offsetSeconds }
            .values
            .sortedBy { it.offsetSeconds }

    private fun validateOptionalBase64(rawBase64: String?): String? {
        if (rawBase64.isNullOrBlank()) return null
        val trimmed = rawBase64.trim()
        try {
            Base64.getDecoder().decode(trimmed)
        } catch (ex: IllegalArgumentException) {
            throw IllegalArgumentException("rawHeaderBase64 is not valid Base64", ex)
        }
        return trimmed
    }
}
