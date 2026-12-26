package com.nadi.zadmuslim;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

public class ReminderReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        String action = intent.getAction();

        if (Intent.ACTION_BOOT_COMPLETED.equals(action) ||
            Intent.ACTION_TIME_CHANGED.equals(action) ||
            Intent.ACTION_TIMEZONE_CHANGED.equals(action) ||
            Intent.ACTION_DATE_CHANGED.equals(action)) {
            ReminderScheduler.scheduleAll(context);
            return;
        }

        String title = intent.getStringExtra("title");
        String message = intent.getStringExtra("message");
        if (title != null && message != null) {
            showNotification(context, title, message);
        }

        ReminderScheduler.scheduleAll(context);
    }

    private void showNotification(Context context, String title, String message) {
        NotificationManager manager =
            (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager == null) return;

        String channelId = "zad_reminders";
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                channelId, "تنبيهات زاد المسلم",
                NotificationManager.IMPORTANCE_HIGH);
            channel.setDescription("تنبيهات الصلاة والأذكار والقرآن");
            manager.createNotificationChannel(channel);
        }

        Intent open = new Intent(context, MainActivity.class);
        PendingIntent content = PendingIntent.getActivity(context, 30001, open,
            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Notification.Builder builder = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
            ? new Notification.Builder(context, channelId)
            : new Notification.Builder(context);

        builder.setSmallIcon(context.getApplicationInfo().icon)
            .setContentTitle(title)
            .setContentText(message)
            .setContentIntent(content)
            .setAutoCancel(true)
            .setCategory(Notification.CATEGORY_REMINDER)
            .setPriority(Notification.PRIORITY_HIGH);

        try {
            manager.notify((int) (System.currentTimeMillis() & 0x7fffffff), builder.build());
        } catch (SecurityException e) {
            android.util.Log.e("ZadReminders", "Notification permission not granted", e);
        }
    }
}
