package bortman.co.casiomcp.controller

import bortman.co.casiomcp.dto.WorkoutBatchSyncRequest
import bortman.co.casiomcp.dto.WorkoutDetailDto
import bortman.co.casiomcp.dto.WorkoutSummaryDto
import bortman.co.casiomcp.dto.WorkoutSyncResponse
import bortman.co.casiomcp.service.WorkoutAnalyticsService
import bortman.co.casiomcp.service.WorkoutIngestionService
import jakarta.validation.Valid
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/casio/api/v1")
class WorkoutController(
    private val workoutIngestionService: WorkoutIngestionService,
    private val workoutAnalyticsService: WorkoutAnalyticsService,
) {
    @PostMapping("/sync/workouts")
    fun syncWorkouts(@Valid @RequestBody request: WorkoutBatchSyncRequest): WorkoutSyncResponse =
        workoutIngestionService.syncWorkouts(request)

    @GetMapping("/workouts")
    fun getWorkouts(
        @RequestParam(required = false) fromDate: String?,
        @RequestParam(required = false) toDate: String?,
        @RequestParam(required = false) sportType: String?,
    ): List<WorkoutSummaryDto> = workoutAnalyticsService.getWorkouts(fromDate, toDate, sportType)

    @GetMapping("/workouts/{workoutUid}")
    fun getWorkoutDetails(
        @PathVariable workoutUid: String,
        @RequestParam(required = false) hrBucketSeconds: Int?,
    ): WorkoutDetailDto =
        workoutAnalyticsService.getWorkoutDetails(workoutUid, hrBucketSeconds)
            ?: throw NoSuchElementException("No workout found for workoutUid $workoutUid")
}
