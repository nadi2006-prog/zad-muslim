package com.nadi.zadmuslim;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;

import org.json.JSONObject;

import java.util.Calendar;
import java.util.TimeZone;

public class ReminderScheduler {

    private static final String ACTION_PREFIX = "com.nadi.zadmuslim.REMINDER_";

    public static void scheduleAll(Context context) {
        AlarmManager manager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (manager == null) return;

        cancelOldAlarms(context);

        SharedPreferences prefs = context.getSharedPreferences(
            "reminder_settings", Context.MODE_PRIVATE
        );

        String json = prefs.getString("settings", "");
        if (json == null || json.isEmpty()) return;

        try {
            JSONObject settings = new JSONObject(json);
            Calendar now = Calendar.getInstance(TimeZone.getTimeZone("Asia/Gaza"));

            if (settings.optBoolean("prayerEnabled", false)) {
                int[] indexes = {0, 2, 3, 4, 5};

                for (int d = 0; d < 8; d++) {
                    Calendar day = (Calendar) now.clone();
                    day.add(Calendar.DAY_OF_YEAR, d);
                    Calendar[] times = PrayerTimes.calculate(day);

                    for (int i = 0; i < indexes.length; i++) {
                        Calendar time = times[indexes[i]];
                        if (time == null || time.getTimeInMillis() <= now.getTimeInMillis()) continue;

                        String name = PrayerTimes.NAMES[indexes[i]];
                        schedule(context, manager, time, 10000 + d * 10 + i,
                            "prayer", name, "حان الآن وقت صلاة " + name);
                    }
                }
            }

            addDaily(context, manager, settings, now,
                "morningEnabled", "morningTime", 20001,
                "morning", "أذكار الصباح", "حان وقت أذكار الصباح");

            addDaily(context, manager, settings, now,
                "eveningEnabled", "eveningTime", 20002,
                "evening", "أذكار المساء", "حان وقت أذكار المساء");

            addDaily(context, manager, settings, now,
                "tasbihEnabled", "tasbihTime", 20003,
                "tasbih", "التسبيح والاستغفار", "حان وقت التسبيح والاستغفار");

            addDaily(context, manager, settings, now,
                "quranEnabled", "quranTime", 20004,
                "quran", "ورد القرآن", "حان وقت ورد القرآن");

            if (settings.optBoolean("fridayEnabled", false)) {
                int[] hm = parseTime(settings.optString("fridayTime", "09:00"));

                for (int d = 0; d < 15; d++) {
                    Calendar day = (Calendar) now.clone();
                    day.add(Calendar.DAY_OF_YEAR, d);

                    if (day.get(Calendar.DAY_OF_WEEK) != Calendar.FRIDAY) continue;

                    setTime(day, hm[0], hm[1]);
                    if (day.getTimeInMillis() <= now.getTimeInMillis()) continue;

                    schedule(context, manager, day, 20005 + d,
                        "friday", "تذكير يوم الجمعة",
                        "لا تنسَ سورة الكهف والصلاة على النبي ﷺ");
                }
            }

        } catch (Exception e) {
            android.util.Log.e("ZadReminders", "Scheduling failed", e);
        }
    }

    private static void cancelOldAlarms(Context context) {
        for (int code = 10000; code <= 10074; code++) {
            cancelOne(context, code);
        }

        for (int base : new int[]{20001, 20002, 20003, 20004}) {
            for (int d = 0; d < 8; d++) {
                cancelOne(context, base + d * 100);
            }
        }

        for (int code = 20005; code <= 20019; code++) {
            cancelOne(context, code);
        }
    }

    private static void cancelOne(Context context, int code) {
        Intent intent = new Intent(context, ReminderReceiver.class);
        intent.setAction(ACTION_PREFIX + code);

        PendingIntent pending = PendingIntent.getBroadcast(
            context, code, intent,
            PendingIntent.FLAG_NO_CREATE | PendingIntent.FLAG_IMMUTABLE
        );

        if (pending != null) {
            AlarmManager manager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
            if (manager != null) manager.cancel(pending);
            pending.cancel();
        }
    }

    private static void addDaily(
        Context context, AlarmManager manager, JSONObject settings,
        Calendar now, String enabledKey, String timeKey, int requestCode,
        String type, String title, String message
    ) throws Exception {
        if (!settings.optBoolean(enabledKey, false)) return;

        int[] hm = parseTime(settings.optString(timeKey, "07:00"));

        for (int d = 0; d < 8; d++) {
            Calendar time = (Calendar) now.clone();
            time.add(Calendar.DAY_OF_YEAR, d);
            setTime(time, hm[0], hm[1]);

            if (time.getTimeInMillis() <= now.getTimeInMillis()) continue;

            schedule(context, manager, time, requestCode + d * 100,
                type, title, message);
        }
    }

    private static int[] parseTime(String value) {
        String[] parts = value.split(":");
        if (parts.length != 2) throw new IllegalArgumentException("Invalid reminder time");

        int hour = Integer.parseInt(parts[0]);
        int minute = Integer.parseInt(parts[1]);

        if (hour < 0 || hour > 23 || minute < 0 || minute > 59) {
            throw new IllegalArgumentException("Invalid reminder time");
        }

        return new int[]{hour, minute};
    }

    private static void setTime(Calendar time, int hour, int minute) {
        time.set(Calendar.HOUR_OF_DAY, hour);
        time.set(Calendar.MINUTE, minute);
        time.set(Calendar.SECOND, 0);
        time.set(Calendar.MILLISECOND, 0);
    }

    private static void schedule(
        Context context, AlarmManager manager, Calendar time,
        int requestCode, String type, String title, String message
    ) {
        Intent intent = new Intent(context, ReminderReceiver.class);
        intent.setAction(ACTION_PREFIX + requestCode);
        intent.putExtra("type", type);
        intent.putExtra("title", title);
        intent.putExtra("message", message);

        PendingIntent pending = PendingIntent.getBroadcast(
            context, requestCode, intent,
            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
                && manager.canScheduleExactAlarms()) {
                manager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP, time.getTimeInMillis(), pending
                );
            } else {
                manager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP, time.getTimeInMillis(), pending
                );
            }
        } catch (SecurityException e) {
            android.util.Log.e("ZadReminders", "Alarm permission unavailable", e);
        }
    }
}
