package bortman.co.casiomcp.entity

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table

@Entity
@Table(name = "nightly_recovery")
class NightlyRecoveryEntity(
    @Id
    @Column(name = "report_date", nullable = false)
    var reportDate: String,

    @Column(name = "recharge_status")
    var rechargeStatus: String? = null,

    @Column(name = "recharge_score")
    var rechargeScore: Int? = null,

    @Column(name = "ans_charge")
    var ansCharge: Double? = null,

    @Column(name = "ans_status")
    var ansStatus: String? = null,

    @Column(name = "sleep_charge")
    var sleepCharge: Int? = null,

    @Column(name = "hr_avg_sleep_bpm")
    var hrAvgSleepBpm: Int? = null,

    @Column(name = "hrv_rmssd_ms")
    var hrvRmssdMs: Int? = null,

    @Column(name = "breathing_rate_per_min")
    var breathingRatePerMin: Double? = null,

    @Column(name = "updated_at", nullable = false)
    var updatedAt: String,
)
