package com.hiagomoreno.wallpaper

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

class WallpaperWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        when (WallpaperChanger.changeNow(applicationContext)) {
            is WallpaperChanger.Outcome.Changed -> Result.success()
            // Falha não é repetida: a próxima execução periódica tenta de novo.
            is WallpaperChanger.Outcome.Failed -> Result.failure()
        }
    }

    companion object {
        private const val PERIODIC = "periodic_wallpaper"

        /** Agenda a troca periódica. O WorkManager mantém o agendamento após reiniciar o celular. */
        fun schedule(context: Context, minutes: Long) {
            // 15 minutos é o menor intervalo que o Android permite para tarefas periódicas.
            val request = PeriodicWorkRequestBuilder<WallpaperWorker>(minutes.coerceAtLeast(15), TimeUnit.MINUTES)
                .setInitialDelay(minutes.coerceAtLeast(15), TimeUnit.MINUTES)
                .build()
            WorkManager.getInstance(context)
                .enqueueUniquePeriodicWork(PERIODIC, ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE, request)
        }

        fun cancel(context: Context) {
            WorkManager.getInstance(context).cancelUniqueWork(PERIODIC)
        }

        fun runOnce(context: Context) {
            WorkManager.getInstance(context).enqueue(OneTimeWorkRequestBuilder<WallpaperWorker>().build())
        }
    }
}
