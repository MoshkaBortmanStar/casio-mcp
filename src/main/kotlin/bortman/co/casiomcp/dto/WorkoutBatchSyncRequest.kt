package bortman.co.casiomcp.dto

import jakarta.validation.Valid

data class WorkoutBatchSyncRequest(
    @field:Valid
    val workouts: List<WorkoutSyncRequest> = emptyList(),
)
