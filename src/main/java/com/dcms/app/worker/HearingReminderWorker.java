package com.dcms.app.worker;

import android.Manifest;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;

import androidx.annotation.NonNull;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import com.dcms.app.R;
import com.dcms.app.ui.client.ClientHomeActivity;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QuerySnapshot;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Locale;
import java.util.concurrent.ExecutionException;

public class HearingReminderWorker extends Worker {
    public static final String CHANNEL_ID = "hearing_reminders";
    private static final int REMINDER_WINDOW_HOURS = 24;

    public HearingReminderWorker(
            @NonNull Context context,
            @NonNull WorkerParameters parameters) {
        super(context, parameters);
    }

    @NonNull
    @Override
    public Result doWork() {
        if (FirebaseAuth.getInstance().getCurrentUser() == null) {
            return Result.success();
        }

        String uid = FirebaseAuth.getInstance().getCurrentUser().getUid();
        try {
            QuerySnapshot caseSnapshot = Tasks.await(
                    FirebaseFirestore.getInstance()
                            .collection("cases")
                            .whereEqualTo("clientId", uid)
                            .get());

            for (DocumentSnapshot caseDocument :
                    caseSnapshot.getDocuments()) {
                QuerySnapshot hearingSnapshot = Tasks.await(
                        FirebaseFirestore.getInstance()
                                .collection("hearings")
                                .whereEqualTo("caseId", caseDocument.getId())
                                .get());

                for (DocumentSnapshot hearing :
                        hearingSnapshot.getDocuments()) {
                    Timestamp hearingDate =
                            hearing.getTimestamp("hearingDate");
                    if (hearingDate != null
                            && isWithinReminderWindow(
                                    hearingDate.toDate().getTime())) {
                        showNotification(
                                hearing.getId(),
                                hearing.getString("purpose"),
                                hearingDate,
                                caseDocument.getString("caseNumber"));
                    }
                }
            }
            return Result.success();
        } catch (ExecutionException | InterruptedException error) {
            if (error instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
            return Result.retry();
        }
    }

    private boolean isWithinReminderWindow(long hearingTime) {
        long now = System.currentTimeMillis();
        long windowEnd = now
                + ((long) REMINDER_WINDOW_HOURS * 60L * 60L * 1000L);
        return hearingTime >= now && hearingTime <= windowEnd;
    }

    private void showNotification(
            String hearingId,
            String purpose,
            Timestamp hearingDate,
            String caseNumber) {
        createChannel();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && ContextCompat.checkSelfPermission(
                        getApplicationContext(),
                        Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            return;
        }

        Intent intent = new Intent(
                getApplicationContext(),
                ClientHomeActivity.class);
        intent.setFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK
                | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        PendingIntent pendingIntent = PendingIntent.getActivity(
                getApplicationContext(),
                hearingId.hashCode(),
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT
                        | PendingIntent.FLAG_IMMUTABLE);

        String date = new SimpleDateFormat(
                "dd MMM yyyy, hh:mm a",
                Locale.getDefault()).format(hearingDate.toDate());
        String title = purpose == null || purpose.trim().isEmpty()
                ? "Upcoming hearing"
                : purpose;
        String text = (caseNumber == null ? "" : caseNumber + " - ") + date;

        NotificationCompat.Builder builder =
                new NotificationCompat.Builder(
                        getApplicationContext(),
                        CHANNEL_ID)
                        .setSmallIcon(android.R.drawable.ic_dialog_info)
                        .setContentTitle(title)
                        .setContentText(text)
                        .setStyle(new NotificationCompat
                                .BigTextStyle().bigText(text))
                        .setPriority(NotificationCompat.PRIORITY_HIGH)
                        .setAutoCancel(true)
                        .setContentIntent(pendingIntent);

        NotificationManagerCompat.from(getApplicationContext())
                .notify(hearingId.hashCode(), builder.build());
    }

    private void createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel =
                    new NotificationChannel(
                            CHANNEL_ID,
                            getApplicationContext().getString(
                                    R.string.hearing_reminder_channel_name),
                            NotificationManager.IMPORTANCE_HIGH);
            channel.setDescription(getApplicationContext().getString(
                    R.string.hearing_reminder_channel_description));
            NotificationManager manager =
                    getApplicationContext().getSystemService(
                            NotificationManager.class);
            if (manager != null) manager.createNotificationChannel(channel);
        }
    }
}
