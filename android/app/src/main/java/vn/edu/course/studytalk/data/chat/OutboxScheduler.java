package vn.edu.course.studytalk.data.chat;

import android.content.Context;
import androidx.work.Constraints;
import androidx.work.Data;
import androidx.work.ExistingWorkPolicy;
import androidx.work.NetworkType;
import androidx.work.OneTimeWorkRequest;
import androidx.work.WorkManager;

public final class OutboxScheduler {
    private OutboxScheduler() { }
    public static void schedule(Context context, String account) {
        if (account == null) return;
        OneTimeWorkRequest task = new OneTimeWorkRequest.Builder(OutboxWorker.class)
                .setInputData(new Data.Builder().putString("accountId", account).build())
                .setConstraints(new Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build();
        WorkManager.getInstance(context.getApplicationContext()).enqueueUniqueWork(
                "chat-outbox-" + account, ExistingWorkPolicy.APPEND_OR_REPLACE, task);
    }
}
