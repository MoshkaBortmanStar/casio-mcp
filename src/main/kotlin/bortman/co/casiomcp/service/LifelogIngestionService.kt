package bortman.co.casiomcp.service

import bortman.co.casiomcp.dto.ActivityZoneDto
import bortman.co.casiomcp.dto.LifelogSyncRequest
import bortman.co.casiomcp.dto.LifelogSyncResponse
import bortman.co.casiomcp.dto.NightlyRecoverySyncDto
import bortman.co.casiomcp.entity.DailyActivityEntity
import bortman.co.casiomcp.entity.HeartRateSampleEntity
import bortman.co.casiomcp.entity.HeartRateSampleId
import bortman.co.casiomcp.entity.NightlyRecoveryEntity
import bortman.co.casiomcp.entity.SleepSessionEntity
import bortman.co.casiomcp.entity.SyncDumpEntity
import bortman.co.casiomcp.repository.DailyActivityRepository
import bortman.co.casiomcp.repository.HeartRateSampleRepository
import bortman.co.casiomcp.repository.NightlyRecoveryRepository
import bortman.co.casiomcp.repository.SleepSessionRepository
import bortman.co.casiomcp.repository.SyncDumpRepository
import org.springframework.data.repository.findByIdOrNull
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import tools.jackson.databind.MapperFeature
import tools.jackson.databind.ObjectMapper
import tools.jackson.databind.SerializationFeature
import tools.jackson.databind.json.JsonMapper
import tools.jackson.module.kotlin.readValue
import java.security.MessageDigest
import java.time.Instant
import java.time.LocalDate
import java.util.Base64
import kotlin.math.roundToInt

@Service
class LifelogIngestionService(
    private val syncDumpRepository: SyncDumpRepository,
    private val dailyActivityRepository: DailyActivityRepository,
    private val heartRateSampleRepository: HeartRateSampleRepository,
    private val sleepSessionRepository: SleepSessionRepository,
    private val nightlyRecoveryRepository: NightlyRecoveryRepository,
    private val objectMapper: ObjectMapper,
) {
    private val canonicalJsonMapper: JsonMapper = JsonMapper.builder()
        .configure(MapperFeature.SORT_PROPERTIES_ALPHABETICALLY, true)
        .configure(SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS, true)
        .build()

    @Transactional
    fun ingest(request: LifelogSyncRequest): LifelogSyncResponse {
        val reportDate = validateIsoDate(request.reportDate)
        validateHourlySteps(request.hourlySteps)

        val rawPayload = decodeOptionalBase64(request.rawBase64)
        val canonicalBytes = rawPayload ?: canonicalJsonMapper.writeValueAsBytes(request)
        val dumpSha256 = sha256Hex(canonicalBytes)

        if (syncDumpRepository.existsByDumpSha256(dumpSha256)) {
            return buildDeduplicatedResponse(reportDate, dumpSha256)
        }

        val nowIso = Instant.now().toString()
        syncDumpRepository.save(
            SyncDumpEntity(
                dumpSha256 = dumpSha256,
                reportDate = reportDate,
                capturedAt = request.capturedAt,
                timezoneOffsetMinutes = request.timezoneOffsetMinutes,
                watchModel = request.watchModel,
                rawSizeBytes = canonicalBytes.size,
                rawPayload = rawPayload,
                receivedAt = nowIso,
            ),
        )

        if (request.heartRateSamples.isNotEmpty()) {
            val deduplicatedSamples = request.heartRateSamples
                .associateBy { it.sampleTime }
                .values
                .map { sample ->
                    HeartRateSampleEntity(
                        id = HeartRateSampleId(reportDate = reportDate, sampleTime = sample.sampleTime),
                        bpm = sample.bpm,
                    )
                }
            heartRateSampleRepository.saveAllAndFlush(deduplicatedSamples)
        }

        val storedSamples = heartRateSampleRepository.findByIdReportDateOrderByIdSampleTimeAsc(reportDate)
        val sampleCount = storedSamples.size
        val sampleMinBpm = storedSamples.minOfOrNull { it.bpm }
        val sampleAvgBpm = if (storedSamples.isEmpty()) null else storedSamples.map { it.bpm }.average().roundToInt()
        val sampleMaxBpm = storedSamples.maxOfOrNull { it.bpm }

        val existingActivity = dailyActivityRepository.findByIdOrNull(reportDate)
        val mergedActivity = mergeDailyActivity(
            reportDate = reportDate,
            existing = existingActivity,
            incoming = request,
            sampleMinBpm = sampleMinBpm,
            sampleAvgBpm = sampleAvgBpm,
            sampleMaxBpm = sampleMaxBpm,
            updatedAt = nowIso,
        )
        dailyActivityRepository.save(mergedActivity)

        val existingSleep = sleepSessionRepository.findByIdOrNull(reportDate)
        val hasSleep = if (request.sleep != null) {
            sleepSessionRepository.save(
                SleepSessionEntity(
                    reportDate = reportDate,
                    sleepStart = request.sleep.sleepStart,
                    sleepEnd = request.sleep.sleepEnd,
                    durationMinutes = request.sleep.durationMinutes,
                    sleepScore = request.sleep.sleepScore ?: existingSleep?.sleepScore,
                    deepMinutes = request.sleep.deepMinutes,
                    lightMinutes = request.sleep.lightMinutes,
                    remMinutes = request.sleep.remMinutes,
                    awakeMinutes = request.sleep.awakeMinutes,
                    segmentsJson = objectMapper.writeValueAsString(request.sleep.segments),
                    updatedAt = nowIso,
                ),
            )
            true
        } else {
            existingSleep != null
        }

        val existingRecovery = nightlyRecoveryRepository.findByIdOrNull(reportDate)
        val hasRecovery = if (request.recovery != null) {
            nightlyRecoveryRepository.save(
                mergeNightlyRecovery(
                    reportDate = reportDate,
                    existing = existingRecovery,
                    incoming = request.recovery,
                    updatedAt = nowIso,
                ),
            )
            true
        } else {
            existingRecovery != null
        }

        return LifelogSyncResponse(
            reportDate = reportDate,
            dumpSha256 = dumpSha256,
            deduplicated = false,
            steps = mergedActivity.steps,
            caloriesKcal = mergedActivity.caloriesKcal,
            heartRateSamplesStored = sampleCount,
            hasSleep = hasSleep,
            hasRecovery = hasRecovery,
        )
    }

    private fun buildDeduplicatedResponse(reportDate: String, dumpSha256: String): LifelogSyncResponse {
        val activity = dailyActivityRepository.findByIdOrNull(reportDate)
        val hrCount = heartRateSampleRepository.countByIdReportDate(reportDate)
        val hasSleep = sleepSessionRepository.existsById(reportDate)
        val hasRecovery = nightlyRecoveryRepository.existsById(reportDate)
        return LifelogSyncResponse(
            reportDate = reportDate,
            dumpSha256 = dumpSha256,
            deduplicated = true,
            steps = activity?.steps ?: 0,
            caloriesKcal = activity?.caloriesKcal ?: 0,
            heartRateSamplesStored = hrCount,
            hasSleep = hasSleep,
            hasRecovery = hasRecovery,
        )
    }

    private fun mergeDailyActivity(
        reportDate: String,
        existing: DailyActivityEntity?,
        incoming: LifelogSyncRequest,
        sampleMinBpm: Int?,
        sampleAvgBpm: Int?,
        sampleMaxBpm: Int?,
        updatedAt: String,
    ): DailyActivityEntity {
        val existingHourlySteps = existing?.hourlyStepsJson?.let { objectMapper.readValue<List<Int>>(it) }
        val existingActivityZones = existing?.activityZonesJson?.let { objectMapper.readValue<List<ActivityZoneDto>>(it) }

        val mergedSteps = maxOf(existing?.steps ?: 0, incoming.steps)
        val mergedCalories = maxOf(existing?.caloriesKcal ?: 0, incoming.caloriesKcal)
        val incomingStepGoal = incoming.stepGoal ?: 0
        val mergedStepGoal = if (incomingStepGoal > 0) incomingStepGoal else (existing?.stepGoal ?: 0)
        val mergedDistance = maxNullable(existing?.distanceMeters, incoming.distanceMeters)
        val mergedActiveCalories = maxNullable(existing?.activeCaloriesKcal, incoming.activeCaloriesKcal)
        val mergedHourlySteps = mergeHourlySteps(existingHourlySteps, incoming.hourlySteps)
        val mergedActivityZones = chooseRicherActivityZones(existingActivityZones, incoming.activityZones)

        val mergedHrMin = listOfNotNull(existing?.hrMinBpm, incoming.hrMinBpm, sampleMinBpm).minOrNull()
        val mergedHrMax = listOfNotNull(existing?.hrMaxBpm, incoming.hrMaxBpm, sampleMaxBpm).maxOrNull()
        val mergedHrAvg = sampleAvgBpm ?: incoming.hrAvgBpm ?: existing?.hrAvgBpm
        val mergedRestingHr = incoming.restingHrBpm ?: existing?.restingHrBpm
        val mergedCardioLoad = incoming.cardioLoad?.takeIf { it.isFinite() }?.roundToInt() ?: existing?.cardioLoad
        val mergedCardioStatus = incoming.cardioLoadStatus?.takeIf { it.isNotBlank() } ?: existing?.cardioLoadStatus

        return DailyActivityEntity(
            reportDate = reportDate,
            steps = mergedSteps,
            stepGoal = mergedStepGoal,
            distanceMeters = mergedDistance,
            caloriesKcal = mergedCalories,
            activeCaloriesKcal = mergedActiveCalories,
            hrMinBpm = mergedHrMin,
            hrAvgBpm = mergedHrAvg,
            hrMaxBpm = mergedHrMax,
            restingHrBpm = mergedRestingHr,
            cardioLoad = mergedCardioLoad,
            cardioLoadStatus = mergedCardioStatus,
            hourlyStepsJson = objectMapper.writeValueAsString(mergedHourlySteps),
            activityZonesJson = objectMapper.writeValueAsString(mergedActivityZones),
            updatedAt = updatedAt,
        )
    }

    private fun mergeNightlyRecovery(
        reportDate: String,
        existing: NightlyRecoveryEntity?,
        incoming: NightlyRecoverySyncDto,
        updatedAt: String,
    ): NightlyRecoveryEntity = NightlyRecoveryEntity(
        reportDate = reportDate,
        rechargeStatus = incoming.rechargeStatus ?: existing?.rechargeStatus,
        rechargeScore = incoming.rechargeScore ?: existing?.rechargeScore,
        ansCharge = incoming.ansCharge ?: existing?.ansCharge,
        ansStatus = incoming.ansStatus ?: existing?.ansStatus,
        sleepCharge = incoming.sleepCharge ?: existing?.sleepCharge,
        hrAvgSleepBpm = incoming.hrAvgSleepBpm ?: existing?.hrAvgSleepBpm,
        hrvRmssdMs = incoming.hrvRmssdMs ?: existing?.hrvRmssdMs,
        breathingRatePerMin = incoming.breathingRatePerMin ?: existing?.breathingRatePerMin,
        updatedAt = updatedAt,
    )

    private fun mergeHourlySteps(existing: List<Int>?, incoming: List<Int>): List<Int> =
        List(HOURS_IN_DAY) { hour ->
            val oldVal = existing?.getOrElse(hour) { 0 } ?: 0
            val newVal = incoming.getOrElse(hour) { 0 }
            maxOf(oldVal, newVal)
        }

    private fun chooseRicherActivityZones(
        existing: List<ActivityZoneDto>?,
        incoming: List<ActivityZoneDto>,
    ): List<ActivityZoneDto> {
        if (existing.isNullOrEmpty()) return incoming
        if (incoming.isEmpty()) return existing
        val existingDuration = existing.sumOf { it.durationSeconds }
        val incomingDuration = incoming.sumOf { it.durationSeconds }
        if (incomingDuration > existingDuration) return incoming
        if (incomingDuration < existingDuration) return existing

        val existingSteps = existing.sumOf { it.steps ?: 0 }
        val incomingSteps = incoming.sumOf { it.steps ?: 0 }
        return if (incomingSteps >= existingSteps) incoming else existing
    }

    private fun maxNullable(a: Int?, b: Int?): Int? = when {
        a == null -> b
        b == null -> a
        else -> maxOf(a, b)
    }

    private fun validateIsoDate(raw: String): String = LocalDate.parse(raw.trim()).toString()

    private fun validateHourlySteps(hourlySteps: List<Int>) {
        require(hourlySteps.size <= HOURS_IN_DAY) {
            "hourlySteps must contain at most $HOURS_IN_DAY entries, got ${hourlySteps.size}"
        }
        require(hourlySteps.all { it >= 0 }) {
            "hourlySteps values must be non-negative"
        }
    }

    private fun decodeOptionalBase64(rawBase64: String?): ByteArray? {
        if (rawBase64.isNullOrBlank()) return null
        return try {
            Base64.getDecoder().decode(rawBase64.trim())
        } catch (ex: IllegalArgumentException) {
            throw IllegalArgumentException("rawBase64 is not valid Base64", ex)
        }
    }

    private fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }

    companion object {
        private const val HOURS_IN_DAY = 24
    }
}
