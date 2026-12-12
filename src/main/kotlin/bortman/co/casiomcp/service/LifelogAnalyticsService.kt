package bortman.co.casiomcp.service

import bortman.co.casiomcp.dto.DailyHealthSummaryDto
import bortman.co.casiomcp.dto.DailyTrendItemDto
import bortman.co.casiomcp.dto.HealthStatusDto
import bortman.co.casiomcp.dto.HealthTrendAveragesDto
import bortman.co.casiomcp.dto.HealthTrendsDto
import bortman.co.casiomcp.dto.HeartRateBucketDto
import bortman.co.casiomcp.dto.HeartRateTimelineDto
import bortman.co.casiomcp.dto.SleepAndRecoveryDto
import bortman.co.casiomcp.dto.SyncStatusDto
import bortman.co.casiomcp.dto.toDailyHealthSummaryDto
import bortman.co.casiomcp.dto.toDto
import bortman.co.casiomcp.dto.toSummaryDto
import bortman.co.casiomcp.repository.DailyActivityRepository
import bortman.co.casiomcp.repository.HeartRateSampleRepository
import bortman.co.casiomcp.repository.NightlyRecoveryRepository
import bortman.co.casiomcp.repository.SleepSessionRepository
import bortman.co.casiomcp.repository.SyncDumpRepository
import bortman.co.casiomcp.repository.WorkoutSessionRepository
import jakarta.annotation.PreDestroy
import kotlinx.coroutines.ExecutorCoroutineDispatcher
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.runBlocking
import org.springframework.data.repository.findByIdOrNull
import org.springframework.stereotype.Service
import tools.jackson.databind.ObjectMapper
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.util.concurrent.Executors
import kotlin.math.round

@Service
class LifelogAnalyticsService(
    private val syncDumpRepository: SyncDumpRepository,
    private val dailyActivityRepository: DailyActivityRepository,
    private val heartRateSampleRepository: HeartRateSampleRepository,
    private val sleepSessionRepository: SleepSessionRepository,
    private val nightlyRecoveryRepository: NightlyRecoveryRepository,
    private val workoutSessionRepository: WorkoutSessionRepository,
    private val objectMapper: ObjectMapper,
) {
    private val analyticsCoroutineDispatcher: ExecutorCoroutineDispatcher =
        Executors.newVirtualThreadPerTaskExecutor().asCoroutineDispatcher()

    @PreDestroy
    fun closeDispatcher() {
        analyticsCoroutineDispatcher.close()
    }

    fun getHealthStatus(): HealthStatusDto = runBlocking(analyticsCoroutineDispatcher) {
        coroutineScope {
            val storedDaysDeferred = async { dailyActivityRepository.count().toInt() }
            val latestSyncDeferred = async { syncDumpRepository.findFirstByOrderByIdDesc() }

            val storedDays = storedDaysDeferred.await()
            val latestSync = latestSyncDeferred.await()

            HealthStatusDto(
                status = "UP",
                database = "OK",
                storedDays = storedDays,
                lastSyncAt = latestSync?.receivedAt,
            )
        }
    }

    fun getDailyHealthSummary(date: String?): DailyHealthSummaryDto? {
        val preloadedActivity = if (date.isNullOrBlank()) {
            dailyActivityRepository.findFirstByOrderByReportDateDesc() ?: return null
        } else {
            null
        }
        val targetDate = preloadedActivity?.reportDate ?: parseIsoDate(date!!).toString()
        return runBlocking(analyticsCoroutineDispatcher) {
            coroutineScope {
                val activityDeferred = if (preloadedActivity == null) {
                    async { dailyActivityRepository.findByIdOrNull(targetDate) }
                } else {
                    null
                }
                val sleepDeferred = async { sleepSessionRepository.findByIdOrNull(targetDate) }
                val recoveryDeferred = async { nightlyRecoveryRepository.findByIdOrNull(targetDate) }
                val hrCountDeferred = async { heartRateSampleRepository.countByIdReportDate(targetDate) }
                val workoutsDeferred = async(analyticsCoroutineDispatcher) {
                    workoutSessionRepository.findByWorkoutDateOrderByStartTimeAsc(targetDate)
                }

                val activity = preloadedActivity ?: activityDeferred!!.await() ?: return@coroutineScope null
                val sleep = sleepDeferred.await()?.toDto(objectMapper)
                val recovery = recoveryDeferred.await()?.toDto()
                val hrCount = hrCountDeferred.await()
                val workouts = workoutsDeferred.await().map { it.toSummaryDto(objectMapper) }

                activity.toDailyHealthSummaryDto(
                    objectMapper = objectMapper,
                    heartRateSampleCount = hrCount,
                    sleep = sleep,
                    recovery = recovery,
                    workouts = workouts,
                )
            }
        }
    }

    fun getHealthTrends(fromDate: String, toDate: String): HealthTrendsDto {
        val start = parseIsoDate(fromDate)
        val end = parseIsoDate(toDate)
        require(!start.isAfter(end)) {
            "fromDate ($start) must not be after toDate ($end)"
        }
        val fromIso = start.toString()
        val toIso = end.toString()

        return runBlocking(analyticsCoroutineDispatcher) {
            coroutineScope {
                val activitiesDeferred = async {
                    dailyActivityRepository.findByReportDateBetweenOrderByReportDateAsc(fromIso, toIso)
                }
                val sleepsDeferred = async {
                    sleepSessionRepository.findByReportDateBetweenOrderByReportDateAsc(fromIso, toIso)
                }
                val recoveriesDeferred = async {
                    nightlyRecoveryRepository.findByReportDateBetweenOrderByReportDateAsc(fromIso, toIso)
                }

                val activityByDate = activitiesDeferred.await().associateBy { it.reportDate }
                val sleepByDate = sleepsDeferred.await().associateBy { it.reportDate }
                val recoveryByDate = recoveriesDeferred.await().associateBy { it.reportDate }

                val allDates = (activityByDate.keys + sleepByDate.keys + recoveryByDate.keys).sorted()
                val dailyItems = allDates.map { date ->
                    val activity = activityByDate[date]
                    val sleep = sleepByDate[date]
                    val recovery = recoveryByDate[date]
                    DailyTrendItemDto(
                        reportDate = date,
                        steps = activity?.steps ?: 0,
                        stepGoal = activity?.stepGoal ?: 0,
                        caloriesKcal = activity?.caloriesKcal ?: 0,
                        restingHrBpm = activity?.restingHrBpm,
                        hrAvgBpm = activity?.hrAvgBpm,
                        cardioLoad = activity?.cardioLoad,
                        cardioLoadStatus = activity?.cardioLoadStatus,
                        sleepDurationMinutes = sleep?.durationMinutes,
                        sleepScore = sleep?.sleepScore,
                        rechargeStatus = recovery?.rechargeStatus,
                        ansCharge = recovery?.ansCharge,
                        hrAvgSleepBpm = recovery?.hrAvgSleepBpm,
                        hrvRmssdMs = recovery?.hrvRmssdMs,
                    )
                }

                val averages = HealthTrendAveragesDto(
                    avgSteps = averageInts(activityByDate.values.map { it.steps }),
                    avgCaloriesKcal = averageInts(activityByDate.values.map { it.caloriesKcal }),
                    avgRestingHrBpm = averageInts(activityByDate.values.mapNotNull { it.restingHrBpm }),
                    avgSleepHrBpm = averageInts(recoveryByDate.values.mapNotNull { it.hrAvgSleepBpm }),
                    avgHrvRmssdMs = averageInts(recoveryByDate.values.mapNotNull { it.hrvRmssdMs }),
                    avgSleepDurationMinutes = averageInts(sleepByDate.values.map { it.durationMinutes }),
                    avgSleepScore = averageInts(sleepByDate.values.mapNotNull { it.sleepScore }),
                    avgAnsCharge = averageDoubles(recoveryByDate.values.mapNotNull { it.ansCharge }),
                    avgCardioLoad = averageInts(activityByDate.values.mapNotNull { it.cardioLoad }),
                )

                HealthTrendsDto(
                    fromDate = fromIso,
                    toDate = toIso,
                    daysCount = dailyItems.size,
                    averages = averages,
                    days = dailyItems,
                )
            }
        }
    }

    fun getSleepAndRecovery(date: String?): SleepAndRecoveryDto? {
        if (date.isNullOrBlank()) {
            return runBlocking(analyticsCoroutineDispatcher) {
                coroutineScope {
                    val latestSleepDeferred = async { sleepSessionRepository.findFirstByOrderByReportDateDesc() }
                    val latestRecoveryDeferred = async { nightlyRecoveryRepository.findFirstByOrderByReportDateDesc() }

                    val latestSleep = latestSleepDeferred.await()
                    val latestRecovery = latestRecoveryDeferred.await()
                    val targetDate = listOfNotNull(
                        latestSleep?.reportDate,
                        latestRecovery?.reportDate,
                    ).maxOrNull() ?: return@coroutineScope null

                    SleepAndRecoveryDto(
                        reportDate = targetDate,
                        sleep = latestSleep?.takeIf { it.reportDate == targetDate }?.toDto(objectMapper),
                        recovery = latestRecovery?.takeIf { it.reportDate == targetDate }?.toDto(),
                    )
                }
            }
        }

        val targetDate = parseIsoDate(date).toString()
        return runBlocking(analyticsCoroutineDispatcher) {
            coroutineScope {
                val sleepDeferred = async { sleepSessionRepository.findByIdOrNull(targetDate) }
                val recoveryDeferred = async { nightlyRecoveryRepository.findByIdOrNull(targetDate) }

                val sleep = sleepDeferred.await()?.toDto(objectMapper)
                val recovery = recoveryDeferred.await()?.toDto()
                if (sleep == null && recovery == null) {
                    return@coroutineScope null
                }
                SleepAndRecoveryDto(
                    reportDate = targetDate,
                    sleep = sleep,
                    recovery = recovery,
                )
            }
        }
    }

    fun getHeartRateTimeline(date: String, bucketMinutes: Int?): HeartRateTimelineDto {
        val targetDate = parseIsoDate(date).toString()
        val effectiveBucketMinutes = (bucketMinutes ?: DEFAULT_HR_BUCKET_MINUTES).coerceAtLeast(1)
        val samples = heartRateSampleRepository.findByIdReportDateOrderByIdSampleTimeAsc(targetDate)
            .map { it.toDto() }

        val buckets = samples
            .groupBy { sample ->
                val minuteOfDay = extractMinuteOfDay(sample.sampleTime)
                (minuteOfDay / effectiveBucketMinutes) * effectiveBucketMinutes
            }
            .toSortedMap()
            .map { (bucketStartMinute, bucketSamples) ->
                val hour = bucketStartMinute / 60
                val minute = bucketStartMinute % 60
                val bpms = bucketSamples.map { it.bpm }
                HeartRateBucketDto(
                    windowStart = "%sT%02d:%02d".format(targetDate, hour, minute),
                    minBpm = bpms.min(),
                    avgBpm = roundTo2Decimals(bpms.average()),
                    maxBpm = bpms.max(),
                    sampleCount = bpms.size,
                )
            }

        return HeartRateTimelineDto(
            reportDate = targetDate,
            bucketMinutes = effectiveBucketMinutes,
            totalSamples = samples.size,
            buckets = buckets,
        )
    }

    fun getSyncStatus(): SyncStatusDto = runBlocking(analyticsCoroutineDispatcher) {
        coroutineScope {
            val totalDaysDeferred = async { dailyActivityRepository.count().toInt() }
            val earliestActivityDeferred = async { dailyActivityRepository.findFirstByOrderByReportDateAsc() }
            val latestActivityDeferred = async { dailyActivityRepository.findFirstByOrderByReportDateDesc() }
            val latestSyncDeferred = async { syncDumpRepository.findFirstByOrderByIdDesc() }

            val totalDays = totalDaysDeferred.await()
            val earliestDate = earliestActivityDeferred.await()?.reportDate
            val latestDate = latestActivityDeferred.await()?.reportDate
            val latestSync = latestSyncDeferred.await()

            val missingDates = if (latestDate != null) {
                val latest = LocalDate.parse(latestDate)
                val windowStart = latest.minusDays(6)
                val existingDates = dailyActivityRepository
                    .findByReportDateBetweenOrderByReportDateAsc(
                        fromDate = windowStart.toString(),
                        toDate = latest.toString(),
                    )
                    .mapTo(HashSet()) { it.reportDate }
                (0L..6L)
                    .map { windowStart.plusDays(it).toString() }
                    .filter { it !in existingDates }
            } else {
                emptyList()
            }

            SyncStatusDto(
                totalStoredDays = totalDays,
                earliestDate = earliestDate,
                latestDate = latestDate,
                lastSyncAt = latestSync?.receivedAt,
                watchModel = latestSync?.watchModel,
                missingDatesLast7Days = missingDates,
            )
        }
    }

    private fun parseIsoDate(raw: String): LocalDate = LocalDate.parse(raw.trim())

    private fun extractMinuteOfDay(sampleTime: String): Int {
        val trimmed = sampleTime.trim()
        val time = runCatching { OffsetDateTime.parse(trimmed).toLocalTime() }.getOrNull()
            ?: runCatching { LocalDateTime.parse(trimmed).toLocalTime() }.getOrNull()
            ?: runCatching { Instant.parse(trimmed).atZone(ZoneOffset.UTC).toLocalTime() }.getOrNull()
            ?: runCatching { LocalTime.parse(trimmed) }.getOrNull()
            ?: throw IllegalArgumentException("Unparseable heart rate sampleTime: $sampleTime")
        return time.hour * 60 + time.minute
    }

    private fun averageInts(values: List<Int>): Double? =
        if (values.isEmpty()) null else roundTo2Decimals(values.average())

    private fun averageDoubles(values: List<Double>): Double? =
        if (values.isEmpty()) null else roundTo2Decimals(values.average())

    private fun roundTo2Decimals(value: Double): Double = round(value * 100.0) / 100.0

    companion object {
        const val DEFAULT_HR_BUCKET_MINUTES = 15
    }
}
