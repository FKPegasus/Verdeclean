package com.example.service

import android.app.job.JobInfo
import android.app.job.JobScheduler
import android.content.ComponentName
import android.content.Context
import com.example.data.local.ScheduleConfigEntity

object ScheduleManager {
    private const val JOB_ID = 42071

    fun syncSchedule(context: Context, config: ScheduleConfigEntity) {
        val scheduler = context.getSystemService(Context.JOB_SCHEDULER_SERVICE) as JobScheduler
        if (!config.isEnabled) {
            scheduler.cancel(JOB_ID)
            return
        }
        val component = ComponentName(context, VerdeCleanJobService::class.java)
        val intervalMillis = config.intervalHours.coerceAtLeast(1) * 60L * 60L * 1000L
        val info = JobInfo.Builder(JOB_ID, component)
            .setPeriodic(intervalMillis.coerceAtLeast(15L * 60L * 1000L))
            .setRequiresCharging(config.requireCharging)
            .setRequiresDeviceIdle(config.requireIdle)
            .setPersisted(true)
            .build()
        runCatching { scheduler.schedule(info) }
    }

    fun isJobScheduled(context: Context): Boolean {
        val scheduler = context.getSystemService(Context.JOB_SCHEDULER_SERVICE) as JobScheduler
        return scheduler.allPendingJobs.any { it.id == JOB_ID }
    }
}
