package com.example.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File

class RenderJobRepository(private val dao: RenderJobDao) {
    val allJobs: Flow<List<RenderJobEntity>> = dao.observeAll()

    suspend fun insert(job: RenderJobEntity): Long = dao.insert(job)

    suspend fun markExportedToGallery(id: Long, uri: String) {
        dao.updateGalleryUri(id, uri)
    }

    suspend fun delete(job: RenderJobEntity) {
        withContext(Dispatchers.IO) {
            runCatching { File(job.outputFilePath).delete() }
            job.thumbnailPath?.let { path -> runCatching { File(path).delete() } }
        }
        dao.deleteById(job.id)
    }
}
