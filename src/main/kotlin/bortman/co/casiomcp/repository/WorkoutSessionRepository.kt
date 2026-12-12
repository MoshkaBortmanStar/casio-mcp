package bortman.co.casiomcp.repository

import bortman.co.casiomcp.entity.WorkoutSessionEntity
import org.springframework.data.jpa.repository.JpaRepository

interface WorkoutSessionRepository : JpaRepository<WorkoutSessionEntity, Long> {
    fun findByWorkoutUid(workoutUid: String): WorkoutSessionEntity?

    fun findByWorkoutDateOrderByStartTimeAsc(workoutDate: String): List<WorkoutSessionEntity>

    fun findFirst20ByOrderByStartTimeDesc(): List<WorkoutSessionEntity>

    fun findFirst20BySportTypeOrderByStartTimeDesc(sportType: String): List<WorkoutSessionEntity>

    fun findByWorkoutDateBetweenOrderByStartTimeDesc(
        fromDate: String,
        toDate: String,
    ): List<WorkoutSessionEntity>

    fun findBySportTypeAndWorkoutDateBetweenOrderByStartTimeDesc(
        sportType: String,
        fromDate: String,
        toDate: String,
    ): List<WorkoutSessionEntity>

    fun findByWorkoutDateGreaterThanEqualOrderByStartTimeDesc(
        fromDate: String,
    ): List<WorkoutSessionEntity>

    fun findBySportTypeAndWorkoutDateGreaterThanEqualOrderByStartTimeDesc(
        sportType: String,
        fromDate: String,
    ): List<WorkoutSessionEntity>

    fun findByWorkoutDateLessThanEqualOrderByStartTimeDesc(
        toDate: String,
    ): List<WorkoutSessionEntity>

    fun findBySportTypeAndWorkoutDateLessThanEqualOrderByStartTimeDesc(
        sportType: String,
        toDate: String,
    ): List<WorkoutSessionEntity>
}
