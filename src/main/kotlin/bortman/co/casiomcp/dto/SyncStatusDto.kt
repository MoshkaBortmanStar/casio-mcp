package bortman.co.casiomcp.dto

data class SyncStatusDto(
    val totalStoredDays: Int,
    val earliestDate: String?,
    val latestDate: String?,
    val lastSyncAt: String?,
    val watchModel: String?,
    val missingDatesLast7Days: List<String>,
)
