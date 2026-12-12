package bortman.co.casiomcp.dto

data class WorkoutSyncResponse(
    val receivedCount: Int,
    val insertedCount: Int,
    val updatedCount: Int,
    val workoutUids: List<String>,
)
