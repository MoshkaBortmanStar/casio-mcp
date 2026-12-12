package bortman.co.casiomcp

import bortman.co.casiomcp.dto.DailyHealthSummaryDto
import bortman.co.casiomcp.dto.WorkoutBatchSyncRequest
import bortman.co.casiomcp.dto.WorkoutDetailDto
import bortman.co.casiomcp.dto.WorkoutSummaryDto
import bortman.co.casiomcp.dto.WorkoutSyncResponse
import bortman.co.casiomcp.service.LifelogIngestionService
import bortman.co.casiomcp.service.WorkoutAnalyticsService
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.MethodOrderer
import org.junit.jupiter.api.Order
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestMethodOrder
import org.junit.jupiter.api.io.TempDir
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.web.server.LocalServerPort
import org.springframework.http.HttpHeaders
import org.springframework.http.MediaType
import org.springframework.test.context.DynamicPropertyRegistry
import org.springframework.test.context.DynamicPropertySource
import tools.jackson.databind.ObjectMapper
import tools.jackson.module.kotlin.readValue
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.file.Path

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestMethodOrder(MethodOrderer.OrderAnnotation::class)
class WorkoutRestAndAnalyticsIntegrationTest {

    @LocalServerPort
    private var serverPort: Int = 0

    @Autowired
    private lateinit var objectMapper: ObjectMapper

    @Autowired
    private lateinit var lifelogIngestionService: LifelogIngestionService

    private val httpClient: HttpClient = HttpClient.newHttpClient()

    private fun baseUrl(path: String): URI = URI.create("http://127.0.0.1:$serverPort$path")

    @Test
    @Order(1)
    fun workoutEndpointsRejectMissingOrInvalidBearerTokenWith401() {
        val batchJson = objectMapper.writeValueAsString(
            WorkoutBatchSyncRequest(listOf(WorkoutTestFixtures.GYM_BENCH_PRESS_WORKOUT_REQUEST)),
        )

        val unauthenticatedSyncResponse = httpClient.send(
            HttpRequest.newBuilder(baseUrl("/casio/api/v1/sync/workouts"))
                .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .POST(HttpRequest.BodyPublishers.ofString(batchJson))
                .build(),
            HttpResponse.BodyHandlers.ofString(),
        )
        assertEquals(401, unauthenticatedSyncResponse.statusCode())

        val invalidTokenListResponse = httpClient.send(
            HttpRequest.newBuilder(baseUrl("/casio/api/v1/workouts"))
                .header(HttpHeaders.AUTHORIZATION, "Bearer ${LifelogTestFixtures.INVALID_PHONE_BEARER_TOKEN}")
                .GET()
                .build(),
            HttpResponse.BodyHandlers.ofString(),
        )
        assertEquals(401, invalidTokenListResponse.statusCode())
    }

    @Test
    @Order(2)
    fun syncWorkoutsPerformsIdempotentUpsertForGymAndRunningSessions() {
        val initialBatch = WorkoutBatchSyncRequest(
            workouts = listOf(
                WorkoutTestFixtures.GYM_BENCH_PRESS_WORKOUT_REQUEST,
                WorkoutTestFixtures.EVENING_5K_RUNNING_WORKOUT_REQUEST,
            ),
        )
        val firstSyncResponse = postWorkoutSync(initialBatch)
        assertEquals(200, firstSyncResponse.statusCode())

        val firstSyncBody = objectMapper.readValue<WorkoutSyncResponse>(firstSyncResponse.body())
        assertEquals(2, firstSyncBody.receivedCount)
        assertEquals(2, firstSyncBody.insertedCount)
        assertEquals(0, firstSyncBody.updatedCount)
        assertEquals(
            listOf(
                WorkoutTestFixtures.GYM_BENCH_PRESS_WORKOUT_UID,
                WorkoutTestFixtures.EVENING_5K_RUNNING_WORKOUT_UID,
            ),
            firstSyncBody.workoutUids,
        )

        val upsertBatch = WorkoutBatchSyncRequest(
            workouts = listOf(
                WorkoutTestFixtures.GYM_BENCH_PRESS_UPDATED_WORKOUT_REQUEST,
                WorkoutTestFixtures.MORNING_BRISK_WALKING_WORKOUT_REQUEST,
            ),
        )
        val secondSyncResponse = postWorkoutSync(upsertBatch)
        assertEquals(200, secondSyncResponse.statusCode())

        val secondSyncBody = objectMapper.readValue<WorkoutSyncResponse>(secondSyncResponse.body())
        assertEquals(2, secondSyncBody.receivedCount)
        assertEquals(1, secondSyncBody.insertedCount)
        assertEquals(1, secondSyncBody.updatedCount)
        assertEquals(
            listOf(
                WorkoutTestFixtures.GYM_BENCH_PRESS_WORKOUT_UID,
                WorkoutTestFixtures.MORNING_BRISK_WALKING_WORKOUT_UID,
            ),
            secondSyncBody.workoutUids,
        )
    }

    @Test
    @Order(3)
    fun getWorkoutsSupportsListingDateRangeAndSportTypeFiltering() {
        val allWorkoutsResponse = authorizedGet("/casio/api/v1/workouts")
        assertEquals(200, allWorkoutsResponse.statusCode())
        val allWorkouts = objectMapper.readValue<List<WorkoutSummaryDto>>(allWorkoutsResponse.body())
        assertEquals(3, allWorkouts.size)
        assertEquals(WorkoutTestFixtures.EVENING_5K_RUNNING_WORKOUT_UID, allWorkouts[0].workoutUid)
        assertEquals(WorkoutTestFixtures.MORNING_BRISK_WALKING_WORKOUT_UID, allWorkouts[1].workoutUid)
        assertEquals(WorkoutTestFixtures.GYM_BENCH_PRESS_WORKOUT_UID, allWorkouts[2].workoutUid)
        assertEquals("Bench Press & Upper Body (Updated)", allWorkouts[2].title)
        assertEquals(415, allWorkouts[2].caloriesKcal)
        assertEquals(54, allWorkouts[2].cardioLoad)
        assertEquals(5, allWorkouts[2].hrZones.size)
        assertEquals(4, allWorkouts[2].lapCount)

        val gymFilteredResponse = authorizedGet(
            "/casio/api/v1/workouts?fromDate=${LifelogTestFixtures.PRIMARY_REPORT_DATE}&toDate=${LifelogTestFixtures.SECONDARY_REPORT_DATE}&sportType=GYM_WORKOUT",
        )
        assertEquals(200, gymFilteredResponse.statusCode())
        val gymWorkouts = objectMapper.readValue<List<WorkoutSummaryDto>>(gymFilteredResponse.body())
        assertEquals(1, gymWorkouts.size)
        assertEquals(WorkoutTestFixtures.GYM_BENCH_PRESS_WORKOUT_UID, gymWorkouts[0].workoutUid)
        assertEquals(52, gymWorkouts[0].carbsPct)
        assertEquals(43, gymWorkouts[0].fatPct)
        assertEquals(5, gymWorkouts[0].proteinPct)

        val runningOnlyResponse = authorizedGet("/casio/api/v1/workouts?sportType=running")
        assertEquals(200, runningOnlyResponse.statusCode())
        val runningWorkouts = objectMapper.readValue<List<WorkoutSummaryDto>>(runningOnlyResponse.body())
        assertEquals(1, runningWorkouts.size)
        assertEquals(WorkoutTestFixtures.EVENING_5K_RUNNING_WORKOUT_UID, runningWorkouts[0].workoutUid)
        assertEquals(5020, runningWorkouts[0].distanceMeters)
        assertEquals(303, runningWorkouts[0].avgPaceSecPerKm)
        assertEquals(5, runningWorkouts[0].lapCount)
    }

    @Test
    @Order(4)
    fun getWorkoutDetailsReturnsFullMetricsWithBucketedHeartRateCurveAnd404ForUnknownUid() {
        val gymDetailResponse = authorizedGet(
            "/casio/api/v1/workouts/${WorkoutTestFixtures.GYM_BENCH_PRESS_WORKOUT_UID}",
        )
        assertEquals(200, gymDetailResponse.statusCode())
        val gymDetail = objectMapper.readValue<WorkoutDetailDto>(gymDetailResponse.body())
        assertEquals(WorkoutTestFixtures.GYM_BENCH_PRESS_WORKOUT_UID, gymDetail.workoutUid)
        assertEquals(WorkoutAnalyticsService.DEFAULT_WORKOUT_HR_BUCKET_SECONDS, gymDetail.hrBucketSeconds)
        assertEquals(7, gymDetail.hrSampleCount)
        assertEquals(5, gymDetail.hrZones.size)
        assertEquals(4, gymDetail.laps.size)
        assertEquals(3, gymDetail.hrCurve.size)
        assertEquals(0, gymDetail.hrCurve[0].offsetSeconds)
        assertEquals(90, gymDetail.hrCurve[0].minBpm)
        assertEquals(102.0, gymDetail.hrCurve[0].avgBpm)
        assertEquals(114, gymDetail.hrCurve[0].maxBpm)
        assertEquals(3, gymDetail.hrCurve[0].sampleCount)
        assertEquals(30, gymDetail.hrCurve[1].offsetSeconds)
        assertEquals(136, gymDetail.hrCurve[1].minBpm)
        assertEquals(148, gymDetail.hrCurve[1].maxBpm)
        assertEquals(60, gymDetail.hrCurve[2].offsetSeconds)
        assertEquals(164, gymDetail.hrCurve[2].maxBpm)

        val customBucketResponse = authorizedGet(
            "/casio/api/v1/workouts/${WorkoutTestFixtures.GYM_BENCH_PRESS_WORKOUT_UID}?hrBucketSeconds=60",
        )
        assertEquals(200, customBucketResponse.statusCode())
        val customBucketDetail = objectMapper.readValue<WorkoutDetailDto>(customBucketResponse.body())
        assertEquals(60, customBucketDetail.hrBucketSeconds)
        assertEquals(2, customBucketDetail.hrCurve.size)
        assertEquals(5, customBucketDetail.hrCurve[0].sampleCount)
        assertEquals(2, customBucketDetail.hrCurve[1].sampleCount)

        val unknownUidResponse = authorizedGet(
            "/casio/api/v1/workouts/${WorkoutTestFixtures.UNKNOWN_WORKOUT_UID}",
        )
        assertEquals(404, unknownUidResponse.statusCode())
    }

    @Test
    @Order(5)
    fun dailySummaryConcurrentlyIncludesWorkoutsPerformedThatDay() {
        lifelogIngestionService.ingest(LifelogTestFixtures.SECONDARY_DAY_FULL_PAYLOAD)

        val dailySummaryResponse = authorizedGet(
            "/casio/api/v1/days/${LifelogTestFixtures.SECONDARY_REPORT_DATE}",
        )
        assertEquals(200, dailySummaryResponse.statusCode())
        val summary = objectMapper.readValue<DailyHealthSummaryDto>(dailySummaryResponse.body())
        assertEquals(2, summary.workouts.size)
        assertEquals(WorkoutTestFixtures.MORNING_BRISK_WALKING_WORKOUT_UID, summary.workouts[0].workoutUid)
        assertEquals("WALKING", summary.workouts[0].sportType)
        assertEquals(WorkoutTestFixtures.EVENING_5K_RUNNING_WORKOUT_UID, summary.workouts[1].workoutUid)
        assertEquals("RUNNING", summary.workouts[1].sportType)
    }

    @Test
    @Order(6)
    fun invalidWorkoutDateRangeOrBase64Returns400BadRequest() {
        val invertedRangeResponse = authorizedGet(
            "/casio/api/v1/workouts?fromDate=${LifelogTestFixtures.SECONDARY_REPORT_DATE}&toDate=${LifelogTestFixtures.PRIMARY_REPORT_DATE}",
        )
        assertEquals(400, invertedRangeResponse.statusCode())

        val invalidBase64Workout = WorkoutTestFixtures.GYM_BENCH_PRESS_WORKOUT_REQUEST.copy(
            workoutUid = "DW-H5600-1_2026-12-13T10:00:00+03:00",
            rawHeaderBase64 = INVALID_WORKOUT_HEADER_BASE64,
        )
        val badBase64Response = postWorkoutSync(WorkoutBatchSyncRequest(listOf(invalidBase64Workout)))
        assertEquals(400, badBase64Response.statusCode())
        assertTrue(badBase64Response.body().contains("rawHeaderBase64"))
    }

    private fun postWorkoutSync(request: WorkoutBatchSyncRequest): HttpResponse<String> =
        httpClient.send(
            HttpRequest.newBuilder(baseUrl("/casio/api/v1/sync/workouts"))
                .header(HttpHeaders.AUTHORIZATION, "Bearer ${LifelogTestFixtures.VALID_PHONE_BEARER_TOKEN}")
                .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(request)))
                .build(),
            HttpResponse.BodyHandlers.ofString(),
        )

    private fun authorizedGet(path: String): HttpResponse<String> =
        httpClient.send(
            HttpRequest.newBuilder(baseUrl(path))
                .header(HttpHeaders.AUTHORIZATION, "Bearer ${LifelogTestFixtures.VALID_PHONE_BEARER_TOKEN}")
                .GET()
                .build(),
            HttpResponse.BodyHandlers.ofString(),
        )

    companion object {
        private const val INVALID_WORKOUT_HEADER_BASE64 = "%%%not-valid-base64%%%"

        @TempDir
        @JvmStatic
        lateinit var tempDatabaseDirectory: Path

        @DynamicPropertySource
        @JvmStatic
        fun registerProperties(registry: DynamicPropertyRegistry) {
            registry.add("casiomcp.db.path") {
                tempDatabaseDirectory.resolve("casio-workouts-rest-test.db").toString()
            }
            registry.add("casiomcp.auth.token-sha256") {
                LifelogTestFixtures.VALID_PHONE_TOKEN_SHA256
            }
        }
    }
}
