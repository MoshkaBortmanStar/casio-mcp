package bortman.co.casiomcp.entity

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Table

@Entity
@Table(name = "workout_sessions")
class WorkoutSessionEntity(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    var id: Long? = null,

    @Column(name = "workout_uid", nullable = false, unique = true)
    var workoutUid: String,

    @Column(name = "workout_date", nullable = false)
    var workoutDate: String,

    @Column(name = "start_time", nullable = false)
    var startTime: String,

    @Column(name = "end_time")
    var endTime: String? = null,

    @Column(name = "sport_type", nullable = false)
    var sportType: String,

    @Column(name = "title", nullable = false)
    var title: String,

    @Column(name = "duration_seconds", nullable = false)
    var durationSeconds: Int,

    @Column(name = "calories_kcal", nullable = false)
    var caloriesKcal: Int,

    @Column(name = "distance_meters")
    var distanceMeters: Int? = null,

    @Column(name = "avg_pace_sec_per_km")
    var avgPaceSecPerKm: Int? = null,

    @Column(name = "avg_cadence_spm")
    var avgCadenceSpm: Int? = null,

    @Column(name = "steps")
    var steps: Int? = null,

    @Column(name = "hr_min_bpm")
    var hrMinBpm: Int? = null,

    @Column(name = "hr_avg_bpm")
    var hrAvgBpm: Int? = null,

    @Column(name = "hr_max_bpm")
    var hrMaxBpm: Int? = null,

    @Column(name = "cardio_load")
    var cardioLoad: Int? = null,

    @Column(name = "cardio_load_status")
    var cardioLoadStatus: String? = null,

    @Column(name = "carbs_pct")
    var carbsPct: Int? = null,

    @Column(name = "fat_pct")
    var fatPct: Int? = null,

    @Column(name = "protein_pct")
    var proteinPct: Int? = null,

    @Column(name = "hr_zones_json", nullable = false)
    var hrZonesJson: String,

    @Column(name = "hr_timeline_json", nullable = false)
    var hrTimelineJson: String,

    @Column(name = "laps_json", nullable = false)
    var lapsJson: String,

    @Column(name = "raw_header_base64")
    var rawHeaderBase64: String? = null,

    @Column(name = "updated_at", nullable = false)
    var updatedAt: String,
)
