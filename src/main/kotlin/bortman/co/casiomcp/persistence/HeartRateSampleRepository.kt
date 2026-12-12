package bortman.co.casiomcp.persistence

import bortman.co.casiomcp.model.HeartRateSampleDto
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.core.simple.JdbcClient
import org.springframework.stereotype.Repository
import kotlin.math.roundToInt

data class HeartRateAggregateStats(
    val minBpm: Int?,
    val avgBpm: Int?,
    val maxBpm: Int?,
    val count: Int,
)

@Repository
class HeartRateSampleRepository(
    private val jdbcClient: JdbcClient,
    private val jdbcTemplate: JdbcTemplate,
) {
    fun upsertAll(reportDate: String, samples: List<HeartRateSampleDto>) {
        if (samples.isEmpty()) return
        jdbcTemplate.batchUpdate(
            "INSERT OR REPLACE INTO heart_rate_samples (report_date, sample_time, bpm) VALUES (?, ?, ?)",
            samples,
            samples.size,
        ) { ps, sample ->
            ps.setString(1, reportDate)
            ps.setString(2, sample.sampleTime)
            ps.setInt(3, sample.bpm)
        }
    }

    fun findByDate(reportDate: String): List<HeartRateSampleDto> =
        jdbcClient.sql(
            """
            SELECT sample_time, bpm
            FROM heart_rate_samples
            WHERE report_date = :reportDate
            ORDER BY sample_time ASC
            """.trimIndent(),
        )
            .param("reportDate", reportDate)
            .query { rs, _ ->
                HeartRateSampleDto(
                    sampleTime = rs.getString("sample_time"),
                    bpm = rs.getInt("bpm"),
                )
            }
            .list()

    fun countByDate(reportDate: String): Int =
        jdbcClient.sql("SELECT COUNT(*) FROM heart_rate_samples WHERE report_date = :reportDate")
            .param("reportDate", reportDate)
            .query(Int::class.java)
            .single()

    fun findStatsByDate(reportDate: String): HeartRateAggregateStats =
        jdbcClient.sql(
            """
            SELECT MIN(bpm) AS min_bpm,
                   AVG(bpm) AS avg_bpm,
                   MAX(bpm) AS max_bpm,
                   COUNT(*) AS sample_count
            FROM heart_rate_samples
            WHERE report_date = :reportDate
            """.trimIndent(),
        )
            .param("reportDate", reportDate)
            .query { rs, _ ->
                val count = rs.getInt("sample_count")
                if (count == 0) {
                    HeartRateAggregateStats(null, null, null, 0)
                } else {
                    HeartRateAggregateStats(
                        minBpm = rs.getInt("min_bpm"),
                        avgBpm = rs.getDouble("avg_bpm").roundToInt(),
                        maxBpm = rs.getInt("max_bpm"),
                        count = count,
                    )
                }
            }
            .single()
}
