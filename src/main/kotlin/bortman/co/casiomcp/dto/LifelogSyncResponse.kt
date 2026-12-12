package bortman.co.casiomcp.dto

data class LifelogSyncResponse(
    val reportDate: String,
    val dumpSha256: String,
    val deduplicated: Boolean,
    val steps: Int,
    val caloriesKcal: Int,
    val heartRateSamplesStored: Int,
    val hasSleep: Boolean,
    val hasRecovery: Boolean,
)
