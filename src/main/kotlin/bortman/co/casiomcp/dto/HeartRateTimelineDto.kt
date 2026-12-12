package bortman.co.casiomcp.dto

data class HeartRateBucketDto(
    val windowStart: String,
    val minBpm: Int,
    val avgBpm: Double,
    val maxBpm: Int,
    val sampleCount: Int,
)

data class HeartRateTimelineDto(
    val reportDate: String,
    val bucketMinutes: Int,
    val totalSamples: Int,
    val buckets: List<HeartRateBucketDto>,
)
