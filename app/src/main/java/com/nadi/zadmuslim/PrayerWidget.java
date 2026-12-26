package com.nadi.zadmuslim;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.SystemClock;
import android.widget.RemoteViews;

import java.util.Calendar;
import java.util.TimeZone;

public class PrayerWidget extends AppWidgetProvider {
    private static final String ACTION_REFRESH =
            "com.nadi.zadmuslim.PRAYER_WIDGET_REFRESH";

    @Override
    public void onUpdate(Context context, AppWidgetManager manager, int[] ids) {
        updateAll(context, manager, ids);
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        super.onReceive(context, intent);
        String action = intent.getAction();

        if (ACTION_REFRESH.equals(action)
                || Intent.ACTION_BOOT_COMPLETED.equals(action)
                || Intent.ACTION_TIME_CHANGED.equals(action)
                || Intent.ACTION_TIMEZONE_CHANGED.equals(action)
                || Intent.ACTION_DATE_CHANGED.equals(action)) {

            AppWidgetManager manager = AppWidgetManager.getInstance(context);
            int[] ids = manager.getAppWidgetIds(
                    new ComponentName(context, PrayerWidget.class));
            updateAll(context, manager, ids);
        }
    }

    private void updateAll(Context context, AppWidgetManager manager, int[] ids) {
        if (ids == null || ids.length == 0) return;

        Calendar now = Calendar.getInstance(TimeZone.getTimeZone("Asia/Gaza"));
        Calendar[] times = PrayerTimes.calculate(now);
        int next = PrayerTimes.nextPrayer(now, times);
        Calendar nextTime = PrayerTimes.nextPrayerTime(now);

        long remaining = Math.max(0,
                nextTime.getTimeInMillis() - now.getTimeInMillis());

        for (int id : ids) {
            RemoteViews views = new RemoteViews(
                    context.getPackageName(), R.layout.prayer_widget);

            views.setTextViewText(R.id.next_name,
                    "الصلاة القادمة: " + PrayerTimes.NAMES[next]);
            views.setTextViewText(R.id.fajr_time, PrayerTimes.format(times[0]));
            views.setTextViewText(R.id.sunrise_time, PrayerTimes.format(times[1]));
            views.setTextViewText(R.id.dhuhr_time, PrayerTimes.format(times[2]));
            views.setTextViewText(R.id.asr_time, PrayerTimes.format(times[3]));
            views.setTextViewText(R.id.maghrib_time, PrayerTimes.format(times[4]));
            views.setTextViewText(R.id.isha_time, PrayerTimes.format(times[5]));

            long base = SystemClock.elapsedRealtime() + remaining;
            views.setChronometer(R.id.countdown, base, "باقي %s", true);
            if (Build.VERSION.SDK_INT >= 24) {
                views.setChronometerCountDown(R.id.countdown, true);
            }
            manager.updateAppWidget(id, views);
        }

        scheduleNextRefresh(context, nextTime.getTimeInMillis() + 2000);
    }

    private void scheduleNextRefresh(Context context, long atMillis) {
        Intent intent = new Intent(context, PrayerWidget.class);
        intent.setAction(ACTION_REFRESH);

        PendingIntent pending = PendingIntent.getBroadcast(
                context, 741, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        AlarmManager alarm = (AlarmManager)
                context.getSystemService(Context.ALARM_SERVICE);

        if (alarm != null) {
            if (Build.VERSION.SDK_INT >= 23) {
                alarm.setAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP, atMillis, pending);
            } else {
                alarm.set(AlarmManager.RTC_WAKEUP, atMillis, pending);
            }
        }
    }
}
