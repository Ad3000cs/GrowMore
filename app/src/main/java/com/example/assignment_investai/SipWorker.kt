package com.example.assignment_investai

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import io.github.jan.supabase.auth.auth
import java.util.concurrent.TimeUnit

// Buys due SIPs about once a day, even when the app is closed. Android picks the exact time.
class SipWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        SupabaseClient.client.auth.awaitInitialization()
        // Nothing to do while logged out.
        if (SupabaseClient.client.auth.currentSessionOrNull() == null) return Result.success()

        return try {
            SipRunner.runDue()
            Result.success()
        } catch (exception: Exception) {
            Result.retry()
        }
    }

    companion object {
        fun scheduleDaily(context: Context) {
            val request = PeriodicWorkRequestBuilder<SipWorker>(1, TimeUnit.DAYS)
                .setConstraints(
                    Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
                )
                .build()
            // KEEP leaves an existing schedule alone each time the app starts.
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                "daily-sips", ExistingPeriodicWorkPolicy.KEEP, request
            )
        }
    }
}
