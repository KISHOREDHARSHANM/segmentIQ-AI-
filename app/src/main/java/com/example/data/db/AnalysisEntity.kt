package com.example.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "analysis_history")
data class AnalysisEntity(
    @PrimaryKey val id: String,
    val analysisName: String,
    val datasetName: String,
    val timestampMillis: Long,
    val totalCustomers: Int,
    val clusterCount: Int,
    val recommendedK: Int,
    val inertia: Double,
    val silhouetteScore: Double,
    val highValuePercentage: Double,
    val engineSource: String,
    val usedFeaturesJson: String,
    val resultSnapshotJson: String
)
