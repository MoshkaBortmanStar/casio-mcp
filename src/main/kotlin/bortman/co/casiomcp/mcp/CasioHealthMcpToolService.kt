package bortman.co.casiomcp.mcp

import bortman.co.casiomcp.dto.DailyHealthSummaryDto
import bortman.co.casiomcp.dto.HealthTrendsDto
import bortman.co.casiomcp.dto.HeartRateTimelineDto
import bortman.co.casiomcp.dto.SleepAndRecoveryDto
import bortman.co.casiomcp.dto.SyncStatusDto
import bortman.co.casiomcp.dto.WorkoutDetailDto
import bortman.co.casiomcp.dto.WorkoutSummaryDto
import bortman.co.casiomcp.service.LifelogAnalyticsService
import bortman.co.casiomcp.service.WorkoutAnalyticsService
import org.springframework.ai.tool.annotation.Tool
import org.springframework.ai.tool.annotation.ToolParam
import org.springframework.stereotype.Service

@Service
class CasioHealthMcpToolService(
    private val analyticsService: LifelogAnalyticsService,
    private val workoutAnalyticsService: WorkoutAnalyticsService,
) {
    @Tool(
        name = "get_daily_health_summary",
        description = "Returns the full Casio G-SHOCK DW-H5600-1 daily health snapshot (steps, calories, heart rate summary, hourly steps, 7 activity zones, cardio load, sleep phases, and Nightly Recharge recovery) for a given YYYY-MM-DD date, defaulting to the latest stored date when omitted.",
    )
    fun getDailyHealthSummary(
        @ToolParam(
            description = "Target date in YYYY-MM-DD format. Omit or leave blank to fetch the latest stored day.",
            required = false,
        )
        date: String?,
    ): DailyHealthSummaryDto =
        analyticsService.getDailyHealthSummary(date)
            ?: throw NoSuchElementException(
                if (date.isNullOrBlank()) "No daily health data stored yet"
                else "No daily health data found for date $date",
            )

    @Tool(
        name = "get_health_trends",
        description = "Returns multi-day Casio Lifelog health trends and period averages (steps, calories, resting and nocturnal heart rate, HRV RMSSD, sleep duration and score, ANS charge, cardio load) for an inclusive YYYY-MM-DD date range.",
    )
    fun getHealthTrends(
        @ToolParam(
            description = "Inclusive start date in YYYY-MM-DD format.",
            required = true,
        )
        fromDate: String,
        @ToolParam(
            description = "Inclusive end date in YYYY-MM-DD format.",
            required = true,
        )
        toDate: String,
    ): HealthTrendsDto = analyticsService.getHealthTrends(fromDate, toDate)

    @Tool(
        name = "get_sleep_and_recovery",
        description = "Returns detailed sleep phases (0x53 timeline segments and stage durations) and Nightly Recharge recovery telemetry (0x5A ANS charge, HRV RMSSD ms, nocturnal heart rate, breathing rate) for a given YYYY-MM-DD date, defaulting to the latest date with sleep or recovery data.",
    )
    fun getSleepAndRecovery(
        @ToolParam(
            description = "Target date in YYYY-MM-DD format. Omit or leave blank to fetch the latest date with sleep or recovery data.",
            required = false,
        )
        date: String?,
    ): SleepAndRecoveryDto =
        analyticsService.getSleepAndRecovery(date)
            ?: throw NoSuchElementException(
                if (date.isNullOrBlank()) "No sleep or recovery data stored yet"
                else "No sleep or recovery data found for date $date",
            )

    @Tool(
        name = "get_heart_rate_timeline",
        description = "Returns the intraday heart rate timeline for a given YYYY-MM-DD date aggregated into fixed minute buckets (windowStart, minBpm, avgBpm, maxBpm, sampleCount).",
    )
    fun getHeartRateTimeline(
        @ToolParam(
            description = "Target date in YYYY-MM-DD format.",
            required = true,
        )
        date: String,
        @ToolParam(
            description = "Bucket duration in minutes (minimum 1, defaults to 15).",
            required = false,
        )
        bucketMinutes: Int?,
    ): HeartRateTimelineDto = analyticsService.getHeartRateTimeline(date, bucketMinutes)

    @Tool(
        name = "get_sync_status",
        description = "Returns Casio Lifelog database coverage and sync health: total stored days, earliest and latest stored dates, last sync timestamp, watch model, and any missing dates within the 7-day window ending on the latest stored date.",
    )
    fun getSyncStatus(): SyncStatusDto = analyticsService.getSyncStatus()

    @Tool(
        name = "get_workouts",
        description = "Returns Casio G-SHOCK DW-H5600-1 Activity Log workout summaries (GYM_WORKOUT, RUNNING, WALKING, INTERVAL_TIMER) including duration, calories, distance, average pace, heart rate min/avg/max, cardio load, energy sources (carbs/fat/protein %), 5 heart rate zones, and lap count. Defaults to the latest 20 workouts when date range is omitted.",
    )
    fun getWorkouts(
        @ToolParam(
            description = "Optional inclusive start date in YYYY-MM-DD format.",
            required = false,
        )
        fromDate: String?,
        @ToolParam(
            description = "Optional inclusive end date in YYYY-MM-DD format.",
            required = false,
        )
        toDate: String?,
        @ToolParam(
            description = "Optional sport type filter (e.g. GYM_WORKOUT, RUNNING, WALKING, INTERVAL_TIMER).",
            required = false,
        )
        sportType: String?,
    ): List<WorkoutSummaryDto> = workoutAnalyticsService.getWorkouts(fromDate, toDate, sportType)

    @Tool(
        name = "get_workout_details",
        description = "Returns full Casio G-SHOCK DW-H5600-1 workout details by workoutUid, including 5 heart rate zones, energy sources (carbs/fat/protein %), lap splits, and the heart-rate curve bucketed to hrBucketSeconds (defaults to 30 seconds).",
    )
    fun getWorkoutDetails(
        @ToolParam(
            description = "Unique workout identifier (workoutUid), e.g. DW-H5600-1_2026-12-10T18:00:00+03:00.",
            required = true,
        )
        workoutUid: String,
        @ToolParam(
            description = "Heart rate curve bucket duration in seconds (minimum 1, defaults to 30).",
            required = false,
        )
        hrBucketSeconds: Int?,
    ): WorkoutDetailDto =
        workoutAnalyticsService.getWorkoutDetails(workoutUid, hrBucketSeconds)
            ?: throw NoSuchElementException("No workout found for workoutUid $workoutUid")
}
