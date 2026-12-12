package bortman.co.casiomcp.entity

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table

@Entity
@Table(name = "daily_activity")
class DailyActivityEntity(
    @Id
    @Column(name = "report_date", nullable = false)
    var reportDate: String,

    @Column(name = "steps", nullable = false)
    var steps: Int,

    @Column(name = "step_goal", nullable = false)
    var stepGoal: Int,

    @Column(name = "distance_meters")
    var distanceMeters: Int? = null,

    @Column(name = "calories_kcal", nullable = false)
    var caloriesKcal: Int,

    @Column(name = "active_calories_kcal")
    var activeCaloriesKcal: Int? = null,

    @Column(name = "hr_min_bpm")
    var hrMinBpm: Int? = null,

    @Column(name = "hr_avg_bpm")
    var hrAvgBpm: Int? = null,

    @Column(name = "hr_max_bpm")
    var hrMaxBpm: Int? = null,

    @Column(name = "resting_hr_bpm")
    var restingHrBpm: Int? = null,

    @Column(name = "cardio_load")
    var cardioLoad: Int? = null,

    @Column(name = "cardio_load_status")
    var cardioLoadStatus: String? = null,

    @Column(name = "hourly_steps_json", nullable = false)
    var hourlyStepsJson: String,

    @Column(name = "activity_zones_json", nullable = false)
    var activityZonesJson: String,

    @Column(name = "updated_at", nullable = false)
    var updatedAt: String,
)
