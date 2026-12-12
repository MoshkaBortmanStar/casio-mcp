package bortman.co.casiomcp.dto

data class HealthStatusDto(
    val status: String,
    val database: String,
    val storedDays: Int,
    val lastSyncAt: String?,
)
