package bortman.co.casiomcp.persistence

import bortman.co.casiomcp.model.NightlyRecoveryDto
import org.springframework.jdbc.core.simple.JdbcClient
import org.springframework.stereotype.Repository
import java.sql.ResultSet

@Repository
class NightlyRecoveryRepository(
    private val jdbcClient: JdbcClient,
) {
    fun findByDate(reportDate: String): NightlyRecoveryDto? =
        jdbcClient.sql(
            """
            SELECT report_date, recharge_status, recharge_score, ans_charge, ans_status,
                   sleep_charge, hr_avg_sleep_bpm, hrv_rmssd_ms, breathing_rate_per_min, updated_at
            FROM nightly_recovery
            WHERE report_date = :reportDate
            """.trimIndent(),
        )
            .param("reportDate", reportDate)
            .query { rs, _ -> mapRow(rs) }
            .optional()
            .orElse(null)

    fun findBetweenDates(fromDate: String, toDate: String): List<NightlyRecoveryDto> =
        jdbcClient.sql(
            """
            SELECT report_date, recharge_status, recharge_score, ans_charge, ans_status,
                   sleep_charge, hr_avg_sleep_bpm, hrv_rmssd_ms, breathing_rate_per_min, updated_at
            FROM nightly_recovery
            WHERE report_date >= :fromDate AND report_date <= :toDate
            ORDER BY report_date ASC
            """.trimIndent(),
        )
            .param("fromDate", fromDate)
            .param("toDate", toDate)
            .query { rs, _ -> mapRow(rs) }
            .list()

    fun findLatestDate(): String? =
        jdbcClient.sql("SELECT MAX(report_date) FROM nightly_recovery")
            .query(String::class.java)
            .optional()
            .orElse(null)

    fun upsert(record: NightlyRecoveryDto) {
        jdbcClient.sql(
            """
            INSERT INTO nightly_recovery (
                report_date, recharge_status, recharge_score, ans_charge, ans_status,
                sleep_charge, hr_avg_sleep_bpm, hrv_rmssd_ms, breathing_rate_per_min, updated_at
            ) VALUES (
                :reportDate, :rechargeStatus, :rechargeScore, :ansCharge, :ansStatus,
                :sleepCharge, :hrAvgSleepBpm, :hrvRmssdMs, :breathingRatePerMin, :updatedAt
            )
            ON CONFLICT(report_date) DO UPDATE SET
                recharge_status = excluded.recharge_status,
                recharge_score = excluded.recharge_score,
                ans_charge = excluded.ans_charge,
                ans_status = excluded.ans_status,
                sleep_charge = excluded.sleep_charge,
                hr_avg_sleep_bpm = excluded.hr_avg_sleep_bpm,
                hrv_rmssd_ms = excluded.hrv_rmssd_ms,
                breathing_rate_per_min = excluded.breathing_rate_per_min,
                updated_at = excluded.updated_at
            """.trimIndent(),
        )
            .param("reportDate", record.reportDate)
            .param("rechargeStatus", record.rechargeStatus)
            .param("rechargeScore", record.rechargeScore)
            .param("ansCharge", record.ansCharge)
            .param("ansStatus", record.ansStatus)
            .param("sleepCharge", record.sleepCharge)
            .param("hrAvgSleepBpm", record.hrAvgSleepBpm)
            .param("hrvRmssdMs", record.hrvRmssdMs)
            .param("breathingRatePerMin", record.breathingRatePerMin)
            .param("updatedAt", record.updatedAt)
            .update()
    }

    private fun mapRow(rs: ResultSet): NightlyRecoveryDto = NightlyRecoveryDto(
        reportDate = rs.getString("report_date"),
        rechargeStatus = rs.getString("recharge_status"),
        rechargeScore = rs.getObject("recharge_score")?.let { (it as Number).toInt() },
        ansCharge = rs.getObject("ans_charge")?.let { (it as Number).toDouble() },
        ansStatus = rs.getString("ans_status"),
        sleepCharge = rs.getObject("sleep_charge")?.let { (it as Number).toInt() },
        hrAvgSleepBpm = rs.getObject("hr_avg_sleep_bpm")?.let { (it as Number).toInt() },
        hrvRmssdMs = rs.getObject("hrv_rmssd_ms")?.let { (it as Number).toInt() },
        breathingRatePerMin = rs.getObject("breathing_rate_per_min")?.let { (it as Number).toDouble() },
        updatedAt = rs.getString("updated_at"),
    )
}
