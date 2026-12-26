package com.nadi.zadmuslim;

import java.util.Calendar;
import java.util.TimeZone;
import java.util.Locale;

public class PrayerTimes {
    public static final String[] NAMES = {
        "الفجر", "الشروق", "الظهر", "العصر", "المغرب", "العشاء"
    };

    public static double latitude = 31.3462;
    public static double longitude = 34.3063;

    private static double norm(double x) {
        x %= 360;
        return x < 0 ? x + 360 : x;
    }

    private static double hourAngle(double lat, double dec, double zenith) {
        double p = Math.toRadians(lat);
        double d = Math.toRadians(dec);
        double z = Math.toRadians(zenith);
        double v = (Math.cos(z) - Math.sin(p) * Math.sin(d))
                / (Math.cos(p) * Math.cos(d));
        if (v < -1 || v > 1) return Double.NaN;
        return Math.toDegrees(Math.acos(v));
    }

    public static Calendar[] calculate(Calendar date) {
        TimeZone zone = TimeZone.getTimeZone("Asia/Gaza");
        Calendar day = Calendar.getInstance(zone);
        day.setTimeInMillis(date.getTimeInMillis());
        day.set(Calendar.HOUR_OF_DAY, 12);
        day.set(Calendar.MINUTE, 0);
        day.set(Calendar.SECOND, 0);
        day.set(Calendar.MILLISECOND, 0);

        int n = day.get(Calendar.DAY_OF_YEAR);
        double gamma = 2.0 * Math.PI / 365.0 * (n - 1);
        double eq = 229.18 * (0.000075 + 0.001868 * Math.cos(gamma)
                - 0.032077 * Math.sin(gamma)
                - 0.014615 * Math.cos(2 * gamma)
                - 0.040849 * Math.sin(2 * gamma));
        double decl = 0.006918 - 0.399912 * Math.cos(gamma)
                + 0.070257 * Math.sin(gamma)
                - 0.006758 * Math.cos(2 * gamma)
                + 0.000907 * Math.sin(2 * gamma)
                - 0.002697 * Math.cos(3 * gamma)
                + 0.00148 * Math.sin(3 * gamma);
        double dec = Math.toDegrees(decl);

        int offset = zone.getOffset(day.getTimeInMillis()) / 60000;
        double noon = 720 - 4 * longitude - eq + offset;

        double sunriseAngle = hourAngle(latitude, dec, 90.833);
        double fajrAngle = hourAngle(latitude, dec, 108.0);
        double ishaAngle = hourAngle(latitude, dec, 107.0);

        double p = Math.toRadians(latitude);
        double d = Math.toRadians(dec);
        double asrAltitude = Math.toDegrees(Math.atan(
                1.0 / (1.0 + Math.tan(Math.abs(p - d)))));
        double asrAngle = hourAngle(latitude, dec, 90.0 - asrAltitude);

        double[] mins = {
            noon - 4 * fajrAngle,
            noon - 4 * sunriseAngle,
            noon,
            noon + 4 * asrAngle,
            noon + 4 * sunriseAngle,
            noon + 4 * ishaAngle
        };

        Calendar[] result = new Calendar[6];
        for (int i = 0; i < 6; i++) {
            result[i] = (Calendar) day.clone();
            int value = Double.isNaN(mins[i]) ? 0 : (int)Math.round(mins[i]);
            result[i].add(Calendar.MINUTE, value);
            result[i].setTimeZone(zone);
        }
        return result;
    }

    public static String format(Calendar time) {
        return String.format(Locale.getDefault(), "%02d:%02d",
                time.get(Calendar.HOUR_OF_DAY), time.get(Calendar.MINUTE));
    }

    public static int nextPrayer(Calendar now, Calendar[] times) {
        int[] prayerIndexes = {0, 2, 3, 4, 5};
        for (int i : prayerIndexes) {
            if (times[i].getTimeInMillis() > now.getTimeInMillis()) return i;
        }
        return 0;
    }

    public static Calendar nextPrayerTime(Calendar now) {
        Calendar[] today = calculate(now);
        int[] prayerIndexes = {0, 2, 3, 4, 5};
        for (int i : prayerIndexes) {
            if (today[i].getTimeInMillis() > now.getTimeInMillis()) {
                return today[i];
            }
        }
        Calendar tomorrow = (Calendar) now.clone();
        tomorrow.add(Calendar.DAY_OF_YEAR, 1);
        return calculate(tomorrow)[0];
    }
}
