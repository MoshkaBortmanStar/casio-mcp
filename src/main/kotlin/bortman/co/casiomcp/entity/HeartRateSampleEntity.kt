package bortman.co.casiomcp.entity

import jakarta.persistence.Column
import jakarta.persistence.Embeddable
import jakarta.persistence.EmbeddedId
import jakarta.persistence.Entity
import jakarta.persistence.Table
import java.io.Serializable

@Embeddable
data class HeartRateSampleId(
    @Column(name = "report_date", nullable = false)
    var reportDate: String = "",

    @Column(name = "sample_time", nullable = false)
    var sampleTime: String = "",
) : Serializable

@Entity
@Table(name = "heart_rate_samples")
class HeartRateSampleEntity(
    @EmbeddedId
    var id: HeartRateSampleId,

    @Column(name = "bpm", nullable = false)
    var bpm: Int,
)
