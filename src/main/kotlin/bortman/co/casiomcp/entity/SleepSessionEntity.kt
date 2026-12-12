package bortman.co.casiomcp.entity

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table

@Entity
@Table(name = "sleep_sessions")
class SleepSessionEntity(
    @Id
    @Column(name = "report_date", nullable = false)
    var reportDate: String,

    @Column(name = "sleep_start", nullable = false)
    var sleepStart: String,

    @Column(name = "sleep_end", nullable = false)
    var sleepEnd: String,

    @Column(name = "duration_minutes", nullable = false)
    var durationMinutes: Int,

    @Column(name = "sleep_score")
    var sleepScore: Int? = null,

    @Column(name = "deep_minutes", nullable = false)
    var deepMinutes: Int,

    @Column(name = "light_minutes", nullable = false)
    var lightMinutes: Int,

    @Column(name = "rem_minutes", nullable = false)
    var remMinutes: Int,

    @Column(name = "awake_minutes", nullable = false)
    var awakeMinutes: Int,

    @Column(name = "segments_json", nullable = false)
    var segmentsJson: String,

    @Column(name = "updated_at", nullable = false)
    var updatedAt: String,
)
