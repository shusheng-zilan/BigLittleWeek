package com.biglittle.weeks;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;
import android.media.Ringtone;
import android.media.RingtoneManager;

import java.util.Locale;

public final class CustomAlarmPrefs {
    private static final String FILE_NAME = "custom_alarm_settings";
    private static final String KEY_ENABLED = "enabled";
    private static final String KEY_HOUR = "hour";
    private static final String KEY_MINUTE = "minute";
    private static final String KEY_RINGTONE_URI = "ringtone_uri";
    private static final String KEY_SMALL_WEEK_ONLY = "small_week_only";
    private static final String KEY_HOLIDAY_ADJUST_ENABLED = "holiday_adjust_enabled";
    private static final String KEY_SNOOZE_INTERVAL = "snooze_interval_minutes";
    private static final String KEY_SNOOZE_MAX_COUNT = "snooze_max_count";
    private static final String KEY_SNOOZE_USED_COUNT = "snooze_used_count";

    private CustomAlarmPrefs() {
    }

    public static boolean isEnabled(Context context) {
        return prefs(context).getBoolean(KEY_ENABLED, false);
    }

    public static void setEnabled(Context context, boolean enabled) {
        prefs(context).edit().putBoolean(KEY_ENABLED, enabled).apply();
    }

    public static int getHour(Context context) {
        return prefs(context).getInt(KEY_HOUR, 7);
    }

    public static int getMinute(Context context) {
        return prefs(context).getInt(KEY_MINUTE, 30);
    }

    public static void setTime(Context context, int hour, int minute) {
        prefs(context).edit()
                .putInt(KEY_HOUR, hour)
                .putInt(KEY_MINUTE, minute)
                .apply();
    }

    public static Uri getRingtoneUri(Context context) {
        String value = prefs(context).getString(KEY_RINGTONE_URI, null);
        if (value == null || value.trim().isEmpty()) {
            return RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM);
        }
        return Uri.parse(value);
    }

    public static void setRingtoneUri(Context context, Uri uri) {
        prefs(context).edit()
                .putString(KEY_RINGTONE_URI, uri == null ? "" : uri.toString())
                .apply();
    }

    public static boolean isSmallWeekOnly(Context context) {
        return prefs(context).getBoolean(KEY_SMALL_WEEK_ONLY, false);
    }

    public static void setSmallWeekOnly(Context context, boolean enabled) {
        prefs(context).edit()
                .putBoolean(KEY_SMALL_WEEK_ONLY, enabled)
                .apply();
    }

    public static boolean isHolidayAdjustEnabled(Context context) {
        return prefs(context).getBoolean(KEY_HOLIDAY_ADJUST_ENABLED, false);
    }

    public static void setHolidayAdjustEnabled(Context context, boolean enabled) {
        prefs(context).edit()
                .putBoolean(KEY_HOLIDAY_ADJUST_ENABLED, enabled)
                .apply();
    }

    public static String getRingtoneTitle(Context context) {
        Uri uri = getRingtoneUri(context);
        Ringtone ringtone = RingtoneManager.getRingtone(context, uri);
        if (ringtone == null) {
            return "系统默认闹钟";
        }
        return ringtone.getTitle(context);
    }

    public static int getSnoozeIntervalMinutes(Context context) {
        return prefs(context).getInt(KEY_SNOOZE_INTERVAL, 5);
    }

    public static void setSnoozeIntervalMinutes(Context context, int minutes) {
        prefs(context).edit()
                .putInt(KEY_SNOOZE_INTERVAL, Math.max(1, minutes))
                .apply();
    }

    public static int getSnoozeMaxCount(Context context) {
        return prefs(context).getInt(KEY_SNOOZE_MAX_COUNT, 3);
    }

    public static void setSnoozeMaxCount(Context context, int count) {
        prefs(context).edit()
                .putInt(KEY_SNOOZE_MAX_COUNT, Math.max(0, count))
                .apply();
    }

    public static int getSnoozeUsedCount(Context context) {
        return prefs(context).getInt(KEY_SNOOZE_USED_COUNT, 0);
    }

    public static boolean canSnooze(Context context) {
        return getSnoozeUsedCount(context) < getSnoozeMaxCount(context);
    }

    public static int incrementSnoozeUsedCount(Context context) {
        int next = Math.min(getSnoozeUsedCount(context) + 1, getSnoozeMaxCount(context));
        prefs(context).edit().putInt(KEY_SNOOZE_USED_COUNT, next).apply();
        return next;
    }

    public static void resetSnoozeUsedCount(Context context) {
        prefs(context).edit().putInt(KEY_SNOOZE_USED_COUNT, 0).apply();
    }

    public static String timeText(Context context) {
        return String.format(Locale.CHINA, "%02d:%02d", getHour(context), getMinute(context));
    }

    private static SharedPreferences prefs(Context context) {
        return context.getApplicationContext()
                .getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE);
    }
}
