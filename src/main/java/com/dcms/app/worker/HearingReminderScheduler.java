package com.dcms.app.worker;

import android.content.Context;

import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.PeriodicWorkRequest;
import androidx.work.WorkManager;

import java.util.concurrent.TimeUnit;

public final class HearingReminderScheduler {
    public static final String UNIQUE_WORK_NAME = "hearing_reminders";

    private HearingReminderScheduler() {
    }

    public static void schedule(Context context) {
        PeriodicWorkRequest request =
                new PeriodicWorkRequest.Builder(
                        HearingReminderWorker.class,
                        30,
                        TimeUnit.MINUTES)
                        .build();
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                UNIQUE_WORK_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                request);
    }

    public static void cancel(Context context) {
        WorkManager.getInstance(context)
                .cancelUniqueWork(UNIQUE_WORK_NAME);
    }
}
