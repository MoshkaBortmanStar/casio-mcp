package bortman.co.casiomcp.persistence

import bortman.co.casiomcp.model.SleepSegmentDto
import bortman.co.casiomcp.model.SleepSessionDto
import org.springframework.jdbc.core.simple.JdbcClient
import org.springframework.stereotype.Repository
import tools.jackson.databind.ObjectMapper
import tools.jackson.module.kotlin.readValue
import java.sql.ResultSet

@Repository
class SleepSessionRepository(
    private val jdbcClient: JdbcClient,
    private val objectMapper: ObjectMapper,
) {
    fun findByDate(reportDate: String): SleepSessionDto? =
        jdbcClient.sql(
            """
            SELECT report_date, sleep_start, sleep_end, duration_minutes, sleep_score,
                   deep_minutes, light_minutes, rem_minutes, awake_minutes, segments_json, updated_at
            FROM sleep_sessions
            WHERE report_date = :reportDate
            """.trimIndent(),
        )
            .param("reportDate", reportDate)
            .query { rs, _ -> mapRow(rs) }
            .optional()
            .orElse(null)

    fun findBetweenDates(fromDate: String, toDate: String): List<SleepSessionDto> =
        jdbcClient.sql(
            """
            SELECT report_date, sleep_start, sleep_end, duration_minutes, sleep_score,
                   deep_minutes, light_minutes, rem_minutes, awake_minutes, segments_json, updated_at
            FROM sleep_sessions
            WHERE report_date >= :fromDate AND report_date <= :toDate
            ORDER BY report_date ASC
            """.trimIndent(),
        )
            .param("fromDate", fromDate)
            .param("toDate", toDate)
            .query { rs, _ -> mapRow(rs) }
            .list()

    fun findLatestDate(): String? =
        jdbcClient.sql("SELECT MAX(report_date) FROM sleep_sessions")
            .query(String::class.java)
            .optional()
            .orElse(null)

    fun upsert(record: SleepSessionDto) {
        jdbcClient.sql(
            """
            INSERT INTO sleep_sessions (
                report_date, sleep_start, sleep_end, duration_minutes, sleep_score,
                deep_minutes, light_minutes, rem_minutes, awake_minutes, segments_json, updated_at
            ) VALUES (
                :reportDate, :sleepStart, :sleepEnd, :durationMinutes, :sleepScore,
                :deepMinutes, :lightMinutes, :remMinutes, :awakeMinutes, :segmentsJson, :updatedAt
            )
            ON CONFLICT(report_date) DO UPDATE SET
                sleep_start = excluded.sleep_start,
                sleep_end = excluded.sleep_end,
                duration_minutes = excluded.duration_minutes,
                sleep_score = excluded.sleep_score,
                deep_minutes = excluded.deep_minutes,
                light_minutes = excluded.light_minutes,
                rem_minutes = excluded.rem_minutes,
                awake_minutes = excluded.awake_minutes,
                segments_json = excluded.segments_json,
                updated_at = excluded.updated_at
            """.trimIndent(),
        )
            .param("reportDate", record.reportDate)
            .param("sleepStart", record.sleepStart)
            .param("sleepEnd", record.sleepEnd)
            .param("durationMinutes", record.durationMinutes)
            .param("sleepScore", record.sleepScore)
            .param("deepMinutes", record.deepMinutes)
            .param("lightMinutes", record.lightMinutes)
            .param("remMinutes", record.remMinutes)
            .param("awakeMinutes", record.awakeMinutes)
            .param("segmentsJson", objectMapper.writeValueAsString(record.segments))
            .param("updatedAt", record.updatedAt)
            .update()
    }

    private fun mapRow(rs: ResultSet): SleepSessionDto = SleepSessionDto(
        reportDate = rs.getString("report_date"),
        sleepStart = rs.getString("sleep_start"),
        sleepEnd = rs.getString("sleep_end"),
        durationMinutes = rs.getInt("duration_minutes"),
        sleepScore = rs.getObject("sleep_score")?.let { (it as Number).toInt() },
        deepMinutes = rs.getInt("deep_minutes"),
        lightMinutes = rs.getInt("light_minutes"),
        remMinutes = rs.getInt("rem_minutes"),
        awakeMinutes = rs.getInt("awake_minutes"),
        segments = objectMapper.readValue<List<SleepSegmentDto>>(rs.getString("segments_json")),
        updatedAt = rs.getString("updated_at"),
    )
}
