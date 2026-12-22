package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "render_jobs")
data class RenderJobEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val sourceName: String,
    val outputFilePath: String,
    val thumbnailPath: String?,
    val galleryUri: String?,
    val sourceFps: Double,
    val targetFps: Int,
    val speedFactor: Double,
    val engineName: String,
    val engineShortLabel: String,
    val codecLabel: String,
    val width: Int,
    val height: Int,
    val durationMs: Long,
    val outputFrameCount: Int,
    val sceneCutsDetected: Int,
    val fileSizeBytes: Long,
    val renderElapsedMs: Long,
    val createdAtMs: Long = System.currentTimeMillis()
)
