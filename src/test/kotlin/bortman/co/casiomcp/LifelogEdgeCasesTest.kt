package bortman.co.casiomcp

import bortman.co.casiomcp.dto.LifelogSyncRequest
import bortman.co.casiomcp.service.LifelogAnalyticsService
import bortman.co.casiomcp.service.LifelogIngestionService
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.web.server.LocalServerPort
import org.springframework.http.HttpHeaders
import org.springframework.http.MediaType
import org.springframework.test.context.DynamicPropertyRegistry
import org.springframework.test.context.DynamicPropertySource
import tools.jackson.databind.ObjectMapper
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.file.Path

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class LifelogEdgeCasesTest {

    @LocalServerPort
    private var serverPort: Int = 0

    @Autowired
    private lateinit var ingestionService: LifelogIngestionService

    @Autowired
    private lateinit var analyticsService: LifelogAnalyticsService

    @Autowired
    private lateinit var objectMapper: ObjectMapper

    private val httpClient: HttpClient = HttpClient.newHttpClient()

    @Test
    fun sleepAndRecoveryDefaultsToLatestDayWithSleepEvenWhenNewerActivityOnlyDayExists() {
        ingestionService.ingest(LifelogTestFixtures.MORNING_SLEEP_AND_RECOVERY_PAYLOAD)

        val newerActivityOnlyPayload = LifelogSyncRequest(
            reportDate = ACTIVITY_ONLY_NEXT_DAY_DATE,
            capturedAt = "2026-12-11T14:00:00+03:00",
            timezoneOffsetMinutes = 180,
            watchModel = LifelogTestFixtures.WATCH_MODEL_DW_H5600,
            steps = 4100,
            stepGoal = 10000,
            caloriesKcal = 1250,
            sleep = null,
            recovery = null,
        )
        ingestionService.ingest(newerActivityOnlyPayload)

        val latestSummary = analyticsService.getDailyHealthSummary(null)
        assertNotNull(latestSummary)
        assertEquals(ACTIVITY_ONLY_NEXT_DAY_DATE, latestSummary!!.reportDate)

        val latestSleepAndRecovery = analyticsService.getSleepAndRecovery(null)
        assertNotNull(latestSleepAndRecovery)
        assertEquals(LifelogTestFixtures.PRIMARY_REPORT_DATE, latestSleepAndRecovery!!.reportDate)
        assertEquals(450, latestSleepAndRecovery.sleep!!.durationMinutes)
        assertEquals(68, latestSleepAndRecovery.recovery!!.hrvRmssdMs)
    }

    @Test
    fun heartRateTimelineClampsInvalidBucketSizeAndHandlesDefaultBucket() {
        ingestionService.ingest(LifelogTestFixtures.MORNING_SLEEP_AND_RECOVERY_PAYLOAD)

        val defaultBucketTimeline = analyticsService.getHeartRateTimeline(
            date = LifelogTestFixtures.PRIMARY_REPORT_DATE,
            bucketMinutes = null,
        )
        assertEquals(LifelogAnalyticsService.DEFAULT_HR_BUCKET_MINUTES, defaultBucketTimeline.bucketMinutes)
        assertEquals(2, defaultBucketTimeline.buckets.size)

        val singleMinuteTimeline = analyticsService.getHeartRateTimeline(
            date = LifelogTestFixtures.PRIMARY_REPORT_DATE,
            bucketMinutes = 0,
        )
        assertEquals(1, singleMinuteTimeline.bucketMinutes)
        assertEquals(4, singleMinuteTimeline.buckets.size)

        assertThrows(IllegalArgumentException::class.java) {
            analyticsService.getHealthTrends(
                fromDate = LifelogTestFixtures.SECONDARY_REPORT_DATE,
                toDate = LifelogTestFixtures.PRIMARY_REPORT_DATE,
            )
        }
    }

    @Test
    fun invalidSyncPayloadsReturn400BadRequest() {
        val malformedDatePayload = mapOf(
            "reportDate" to MALFORMED_REPORT_DATE,
            "capturedAt" to "2026-12-10T10:00:00+03:00",
            "watchModel" to LifelogTestFixtures.WATCH_MODEL_DW_H5600,
            "steps" to 500,
        )

        val malformedDateResponse = httpClient.send(
            HttpRequest.newBuilder(URI.create("http://127.0.0.1:$serverPort/casio/api/v1/sync/lifelog"))
                .header(HttpHeaders.AUTHORIZATION, "Bearer ${LifelogTestFixtures.VALID_PHONE_BEARER_TOKEN}")
                .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(malformedDatePayload)))
                .build(),
            HttpResponse.BodyHandlers.ofString(),
        )
        assertEquals(400, malformedDateResponse.statusCode())

        val invalidBase64Payload = LifelogTestFixtures.MORNING_SLEEP_AND_RECOVERY_PAYLOAD.copy(
            reportDate = "2026-12-14",
            rawBase64 = INVALID_BASE64_PAYLOAD_STRING,
        )
        val invalidBase64Response = httpClient.send(
            HttpRequest.newBuilder(URI.create("http://127.0.0.1:$serverPort/casio/api/v1/sync/lifelog"))
                .header(HttpHeaders.AUTHORIZATION, "Bearer ${LifelogTestFixtures.VALID_PHONE_BEARER_TOKEN}")
                .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(invalidBase64Payload)))
                .build(),
            HttpResponse.BodyHandlers.ofString(),
        )
        assertEquals(400, invalidBase64Response.statusCode())
    }

    @Test
    fun acceptsCasioBortmanPayloadWithNullStepGoalAndDecimalCardioLoad() {
        val androidStyleJson = """
            {
              "reportDate": "2026-12-15",
              "capturedAt": "2026-12-15T18:30:00+03:00",
              "timezoneOffsetMinutes": 180,
              "watchModel": "DW-H5600-1",
              "rawBase64": null,
              "steps": 6200,
              "stepGoal": null,
              "distanceMeters": null,
              "caloriesKcal": 1950,
              "activeCaloriesKcal": null,
              "hrMinBpm": 52,
              "hrAvgBpm": 71,
              "hrMaxBpm": 138,
              "restingHrBpm": 54,
              "cardioLoad": 42.5,
              "cardioLoadStatus": "Поддержание",
              "hourlySteps": [0,0,0,0,0,0,0,200,800,1200,400,300,600,500,700,600,500,400,0,0,0,0,0,0],
              "activityZones": [
                {"zoneIndex": 0, "label": "Покой", "durationSeconds": 28800, "steps": null},
                {"zoneIndex": 1, "label": "Низкая", "durationSeconds": 14400, "steps": null}
              ],
              "heartRateSamples": [
                {"sampleTime": "2026-12-15T08:00:00+03:00", "bpm": 64}
              ],
              "sleep": null,
              "recovery": null
            }
        """.trimIndent()

        val response = httpClient.send(
            HttpRequest.newBuilder(URI.create("http://127.0.0.1:$serverPort/casio/api/v1/sync/lifelog"))
                .header(HttpHeaders.AUTHORIZATION, "Bearer ${LifelogTestFixtures.VALID_PHONE_BEARER_TOKEN}")
                .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .POST(HttpRequest.BodyPublishers.ofString(androidStyleJson))
                .build(),
            HttpResponse.BodyHandlers.ofString(),
        )
        assertEquals(200, response.statusCode(), "Expected 200 OK but got ${response.statusCode()}: ${response.body()}")

        val summary = analyticsService.getDailyHealthSummary("2026-12-15")
        assertNotNull(summary)
        assertEquals(0, summary!!.stepGoal)
        assertEquals(43, summary.cardioLoad)
    }

    companion object {
        private const val ACTIVITY_ONLY_NEXT_DAY_DATE = "2026-12-11"
        private const val MALFORMED_REPORT_DATE = "2026-99-99"
        private const val INVALID_BASE64_PAYLOAD_STRING = "!!!not-valid-base64!!!"

        @TempDir
        @JvmStatic
        lateinit var tempDatabaseDirectory: Path

        @DynamicPropertySource
        @JvmStatic
        fun registerProperties(registry: DynamicPropertyRegistry) {
            registry.add("casiomcp.db.path") {
                tempDatabaseDirectory.resolve("casio-edge-cases-test.db").toString()
            }
            registry.add("casiomcp.auth.token-sha256") {
                LifelogTestFixtures.VALID_PHONE_TOKEN_SHA256
            }
        }
    }
}
