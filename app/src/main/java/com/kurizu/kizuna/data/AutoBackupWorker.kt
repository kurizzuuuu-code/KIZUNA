package com.kurizu.kizuna.data

import android.app.Application
import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * Automatic rotating local JSON backup worker.
 * Writes timestamped snapshots into `filesDir/backups/` and keeps the newest N files
 * so users always have a safe local restore point without filling storage.
 */
class AutoBackupWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val app = applicationContext as? Application ?: return@withContext Result.success()
        val repo = KizunaRepository.get(app)
        repo.awaitLoaded()
        val settings = repo.state.value.settings
        if (settings.autoBackupInterval == "off") return@withContext Result.success()
        runCatching {
            performBackup(app, repo, settings.autoBackupMaxFiles)
        }
        Result.success()
    }

    companion object {
        private const val WORK_NAME = "kizuna_auto_backup"

        fun backupsDir(context: Context): File =
            File(context.filesDir, "backups").apply { mkdirs() }

        fun listBackups(context: Context): List<File> =
            backupsDir(context)
                .listFiles { f -> f.isFile && f.name.endsWith(".json", ignoreCase = true) }
                ?.sortedByDescending { it.lastModified() }
                .orEmpty()

        suspend fun performBackup(
            context: Context,
            repo: KizunaRepository,
            maxFiles: Int = 5
        ): File = withContext(Dispatchers.IO) {
            val dir = backupsDir(context)
            val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
            val outFile = File(dir, "kizuna-auto-$stamp.json")
            val json = repo.exportJson()
            val tmp = File(dir, "${outFile.name}.tmp")
            tmp.writeText(json, Charsets.UTF_8)
            if (!tmp.renameTo(outFile)) {
                outFile.writeText(json, Charsets.UTF_8)
                tmp.delete()
            }
            val keep = maxFiles.coerceIn(1, 10)
            listBackups(context).drop(keep).forEach { runCatching { it.delete() } }
            repo.markBackupDone()
            repo.flushPersist()
            outFile
        }

        fun schedule(context: Context, settings: Settings) {
            val wm = WorkManager.getInstance(context)
            val hours = when (settings.autoBackupInterval) {
                "daily" -> 24L
                "weekly" -> 24L * 7L
                else -> 0L
            }
            if (hours <= 0L) {
                wm.cancelUniqueWork(WORK_NAME)
                return
            }
            val request = PeriodicWorkRequestBuilder<AutoBackupWorker>(hours, TimeUnit.HOURS)
                .build()
            wm.enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.UPDATE, request)
        }
    }
}
