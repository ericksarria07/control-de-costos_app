package com.ericksv.gastos.data

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.ericksv.gastos.GastosApp
import java.io.IOException
import java.util.concurrent.TimeUnit

/** Sube la copia a la cuenta aunque se cierre la app. Sin internet, Android espera a que vuelva. */
class CopyWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = try {
        (applicationContext as GastosApp).accountCopies.save()
        Result.success()
    } catch (_: IOException) {
        Result.retry()
    } catch (_: AccountException) {
        // Necesita a la persona: Ajustes muestra el motivo, y el próximo cambio lo intenta otra vez.
        Result.failure()
    }

    companion object {
        private const val NAME = "copia-en-la-cuenta"

        /** Espera un poco para juntar varios cambios seguidos en una sola copia. */
        fun schedule(context: Context) {
            val request = OneTimeWorkRequestBuilder<CopyWorker>()
                .setInitialDelay(15, TimeUnit.SECONDS)
                .setConstraints(Constraints(requiredNetworkType = NetworkType.CONNECTED))
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 1, TimeUnit.MINUTES)
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(NAME, ExistingWorkPolicy.REPLACE, request)
        }

        fun cancel(context: Context) { WorkManager.getInstance(context).cancelUniqueWork(NAME) }
    }
}
