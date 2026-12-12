package bortman.co.casiomcp.persistence

import bortman.co.casiomcp.model.ActivityZoneDto
import org.springframework.jdbc.core.simple.JdbcClient
import org.springframework.stereotype.Repository
import tools.jackson.databind.ObjectMapper
import tools.jackson.module.kotlin.readValue
import java.sql.ResultSet

data class DailyActivityRecord(
    val reportDate: String,
    val steps: Int,
    val stepGoal: Int,
    val distanceMeters: Int?,
    val caloriesKcal: Int,
    val activeCaloriesKcal: Int?,
    val hrMinBpm: Int?,
    val hrAvgBpm: Int?,
    val hrMaxBpm: Int?,
    val restingHrBpm: Int?,
    val cardioLoad: Int?,
    val cardioLoadStatus: String?,
    val hourlySteps: List<Int>,
    val activityZones: List<ActivityZoneDto>,
    val updatedAt: String,
)

data class StoredDateBounds(
    val totalDays: Int,
    val earliestDate: String?,
    val latestDate: String?,
)

@Repository
class DailyActivityRepository(
    private val jdbcClient: JdbcClient,
    private val objectMapper: ObjectMapper,
) {
    fun findByDate(reportDate: String): DailyActivityRecord? =
        jdbcClient.sql(
            """
            SELECT report_date, steps, step_goal, distance_meters, calories_kcal, active_calories_kcal,
                   hr_min_bpm, hr_avg_bpm, hr_max_bpm, resting_hr_bpm, cardio_load, cardio_load_status,
                   hourly_steps_json, activity_zones_json, updated_at
            FROM daily_activity
            WHERE report_date = :reportDate
            """.trimIndent(),
        )
            .param("reportDate", reportDate)
            .query { rs, _ -> mapRow(rs) }
            .optional()
            .orElse(null)

    fun findBetweenDates(fromDate: String, toDate: String): List<DailyActivityRecord> =
        jdbcClient.sql(
            """
            SELECT report_date, steps, step_goal, distance_meters, calories_kcal, active_calories_kcal,
                   hr_min_bpm, hr_avg_bpm, hr_max_bpm, resting_hr_bpm, cardio_load, cardio_load_status,
                   hourly_steps_json, activity_zones_json, updated_at
            FROM daily_activity
            WHERE report_date >= :fromDate AND report_date <= :toDate
            ORDER BY report_date ASC
            """.trimIndent(),
        )
            .param("fromDate", fromDate)
            .param("toDate", toDate)
            .query { rs, _ -> mapRow(rs) }
            .list()

    fun findLatestDate(): String? =
        jdbcClient.sql("SELECT MAX(report_date) FROM daily_activity")
            .query(String::class.java)
            .optional()
            .orElse(null)

    fun findStoredDateBounds(): StoredDateBounds =
        jdbcClient.sql(
            """
            SELECT COUNT(*) AS total_days,
                   MIN(report_date) AS earliest_date,
                   MAX(report_date) AS latest_date
            FROM daily_activity
            """.trimIndent(),
        )
            .query { rs, _ ->
                StoredDateBounds(
                    totalDays = rs.getInt("total_days"),
                    earliestDate = rs.getString("earliest_date"),
                    latestDate = rs.getString("latest_date"),
                )
            }
            .single()

    fun findDatesInRange(fromDate: String, toDate: String): Set<String> =
        jdbcClient.sql(
            """
            SELECT report_date
            FROM daily_activity
            WHERE report_date >= :fromDate AND report_date <= :toDate
            """.trimIndent(),
        )
            .param("fromDate", fromDate)
            .param("toDate", toDate)
            .query(String::class.java)
            .set()

    fun upsert(record: DailyActivityRecord) {
        jdbcClient.sql(
            """
            INSERT INTO daily_activity (
                report_date, steps, step_goal, distance_meters, calories_kcal, active_calories_kcal,
                hr_min_bpm, hr_avg_bpm, hr_max_bpm, resting_hr_bpm, cardio_load, cardio_load_status,
                hourly_steps_json, activity_zones_json, updated_at
            ) VALUES (
                :reportDate, :steps, :stepGoal, :distanceMeters, :caloriesKcal, :activeCaloriesKcal,
                :hrMinBpm, :hrAvgBpm, :hrMaxBpm, :restingHrBpm, :cardioLoad, :cardioLoadStatus,
                :hourlyStepsJson, :activityZonesJson, :updatedAt
            )
            ON CONFLICT(report_date) DO UPDATE SET
                steps = excluded.steps,
                step_goal = excluded.step_goal,
                distance_meters = excluded.distance_meters,
                calories_kcal = excluded.calories_kcal,
                active_calories_kcal = excluded.active_calories_kcal,
                hr_min_bpm = excluded.hr_min_bpm,
                hr_avg_bpm = excluded.hr_avg_bpm,
                hr_max_bpm = excluded.hr_max_bpm,
                resting_hr_bpm = excluded.resting_hr_bpm,
                cardio_load = excluded.cardio_load,
                cardio_load_status = excluded.cardio_load_status,
                hourly_steps_json = excluded.hourly_steps_json,
                activity_zones_json = excluded.activity_zones_json,
                updated_at = excluded.updated_at
            """.trimIndent(),
        )
            .param("reportDate", record.reportDate)
            .param("steps", record.steps)
            .param("stepGoal", record.stepGoal)
            .param("distanceMeters", record.distanceMeters)
            .param("caloriesKcal", record.caloriesKcal)
            .param("activeCaloriesKcal", record.activeCaloriesKcal)
            .param("hrMinBpm", record.hrMinBpm)
            .param("hrAvgBpm", record.hrAvgBpm)
            .param("hrMaxBpm", record.hrMaxBpm)
            .param("restingHrBpm", record.restingHrBpm)
            .param("cardioLoad", record.cardioLoad)
            .param("cardioLoadStatus", record.cardioLoadStatus)
            .param("hourlyStepsJson", objectMapper.writeValueAsString(record.hourlySteps))
            .param("activityZonesJson", objectMapper.writeValueAsString(record.activityZones))
            .param("updatedAt", record.updatedAt)
            .update()
    }

    private fun mapRow(rs: ResultSet): DailyActivityRecord = DailyActivityRecord(
        reportDate = rs.getString("report_date"),
        steps = rs.getInt("steps"),
        stepGoal = rs.getInt("step_goal"),
        distanceMeters = rs.getObject("distance_meters")?.let { (it as Number).toInt() },
        caloriesKcal = rs.getInt("calories_kcal"),
        activeCaloriesKcal = rs.getObject("active_calories_kcal")?.let { (it as Number).toInt() },
        hrMinBpm = rs.getObject("hr_min_bpm")?.let { (it as Number).toInt() },
        hrAvgBpm = rs.getObject("hr_avg_bpm")?.let { (it as Number).toInt() },
        hrMaxBpm = rs.getObject("hr_max_bpm")?.let { (it as Number).toInt() },
        restingHrBpm = rs.getObject("resting_hr_bpm")?.let { (it as Number).toInt() },
        cardioLoad = rs.getObject("cardio_load")?.let { (it as Number).toInt() },
        cardioLoadStatus = rs.getString("cardio_load_status"),
        hourlySteps = objectMapper.readValue(rs.getString("hourly_steps_json")),
        activityZones = objectMapper.readValue(rs.getString("activity_zones_json")),
        updatedAt = rs.getString("updated_at"),
    )
}
