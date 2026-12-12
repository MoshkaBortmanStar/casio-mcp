package bortman.co.casiomcp.service

import bortman.co.casiomcp.dto.WorkoutDetailDto
import bortman.co.casiomcp.dto.WorkoutSummaryDto
import bortman.co.casiomcp.dto.toDetailDto
import bortman.co.casiomcp.dto.toSummaryDto
import bortman.co.casiomcp.repository.WorkoutSessionRepository
import org.springframework.stereotype.Service
import tools.jackson.databind.ObjectMapper
import java.time.LocalDate

@Service
class WorkoutAnalyticsService(
    private val workoutSessionRepository: WorkoutSessionRepository,
    private val objectMapper: ObjectMapper,
) {
    fun getWorkouts(
        fromDate: String?,
        toDate: String?,
        sportType: String?,
    ): List<WorkoutSummaryDto> {
        val parsedFrom = fromDate?.trim()?.takeIf { it.isNotEmpty() }?.let { LocalDate.parse(it) }
        val parsedTo = toDate?.trim()?.takeIf { it.isNotEmpty() }?.let { LocalDate.parse(it) }
        if (parsedFrom != null && parsedTo != null) {
            require(!parsedFrom.isAfter(parsedTo)) {
                "fromDate ($parsedFrom) must not be after toDate ($parsedTo)"
            }
        }
        val normalizedSport = sportType?.trim()?.takeIf { it.isNotEmpty() }?.uppercase()
        val fromIso = parsedFrom?.toString()
        val toIso = parsedTo?.toString()

        val entities = when {
            fromIso != null && toIso != null && normalizedSport != null ->
                workoutSessionRepository.findBySportTypeAndWorkoutDateBetweenOrderByStartTimeDesc(
                    sportType = normalizedSport,
                    fromDate = fromIso,
                    toDate = toIso,
                )

            fromIso != null && toIso != null ->
                workoutSessionRepository.findByWorkoutDateBetweenOrderByStartTimeDesc(
                    fromDate = fromIso,
                    toDate = toIso,
                )

            fromIso != null && normalizedSport != null ->
                workoutSessionRepository.findBySportTypeAndWorkoutDateGreaterThanEqualOrderByStartTimeDesc(
                    sportType = normalizedSport,
                    fromDate = fromIso,
                )

            fromIso != null ->
                workoutSessionRepository.findByWorkoutDateGreaterThanEqualOrderByStartTimeDesc(
                    fromDate = fromIso,
                )

            toIso != null && normalizedSport != null ->
                workoutSessionRepository.findBySportTypeAndWorkoutDateLessThanEqualOrderByStartTimeDesc(
                    sportType = normalizedSport,
                    toDate = toIso,
                )

            toIso != null ->
                workoutSessionRepository.findByWorkoutDateLessThanEqualOrderByStartTimeDesc(
                    toDate = toIso,
                )

            normalizedSport != null ->
                workoutSessionRepository.findFirst20BySportTypeOrderByStartTimeDesc(normalizedSport)

            else ->
                workoutSessionRepository.findFirst20ByOrderByStartTimeDesc()
        }

        return entities.map { it.toSummaryDto(objectMapper) }
    }

    fun getWorkoutDetails(
        workoutUid: String,
        hrBucketSeconds: Int? = null,
    ): WorkoutDetailDto? {
        val trimmedUid = workoutUid.trim()
        require(trimmedUid.isNotEmpty()) { "workoutUid must not be blank" }
        val entity = workoutSessionRepository.findByWorkoutUid(trimmedUid) ?: return null
        val effectiveBucketSeconds = (hrBucketSeconds ?: DEFAULT_WORKOUT_HR_BUCKET_SECONDS).coerceAtLeast(1)
        return entity.toDetailDto(
            objectMapper = objectMapper,
            hrBucketSeconds = effectiveBucketSeconds,
        )
    }

    companion object {
        const val DEFAULT_WORKOUT_HR_BUCKET_SECONDS = 30
    }
}
