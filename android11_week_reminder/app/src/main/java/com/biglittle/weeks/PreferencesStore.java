package com.biglittle.weeks;

import android.content.Context;
import android.content.SharedPreferences;

import java.time.LocalDate;

public final class PreferencesStore {
    private static final String FILE_NAME = "week_reminder_settings";
    private static final String KEY_BASE_MONDAY = "base_monday_epoch_day";
    private static final String KEY_BASE_KIND = "base_kind";
    private static final String KEY_REMINDER_ENABLED = "reminder_enabled";
    private static final String KEY_REMINDER_HOUR = "reminder_hour";
    private static final String KEY_REMINDER_MINUTE = "reminder_minute";
    private static final String KEY_SMALL_WEEK_ALARM_ENABLED = "small_week_alarm_enabled";
    private static final String KEY_SMALL_WEEK_ALARM_STRONG = "small_week_alarm_strong";
    private static final String KEY_SMALL_WEEK_ALARM_SKIP_HOLIDAYS = "small_week_alarm_skip_holidays";
    private static final String KEY_SMALL_WEEK_ALARM_HOUR = "small_week_alarm_hour";
    private static final String KEY_SMALL_WEEK_ALARM_MINUTE = "small_week_alarm_minute";
    private static final String KEY_KEEP_ALIVE_MONITOR_ENABLED = "keep_alive_monitor_enabled";
    private static final String KEY_KEEP_ALIVE_INTERVAL_MINUTES = "keep_alive_interval_minutes";
    private static final String KEY_FOREGROUND_KEEP_ALIVE_ENABLED = "foreground_keep_alive_enabled";

    private PreferencesStore() {
    }

    public static LocalDate getBaseMonday(Context context) {
        long defaultValue = WeekMath.mondayOf(LocalDate.now()).toEpochDay();
        long value = prefs(context).getLong(KEY_BASE_MONDAY, defaultValue);
        return LocalDate.ofEpochDay(value);
    }

    public static void setBaseDate(Context context, LocalDate date) {
        prefs(context).edit()
                .putLong(KEY_BASE_MONDAY, WeekMath.mondayOf(date).toEpochDay())
                .apply();
    }

    public static WeekKind getBaseKind(Context context) {
        int code = prefs(context).getInt(KEY_BASE_KIND, WeekKind.BIG.getCode());
        return WeekKind.fromCode(code);
    }

    public static void setBaseKind(Context context, WeekKind kind) {
        prefs(context).edit()
                .putInt(KEY_BASE_KIND, kind.getCode())
                .apply();
    }

    public static boolean isReminderEnabled(Context context) {
        return prefs(context).getBoolean(KEY_REMINDER_ENABLED, false);
    }

    public static void setReminderEnabled(Context context, boolean enabled) {
        prefs(context).edit()
                .putBoolean(KEY_REMINDER_ENABLED, enabled)
                .apply();
    }

    public static int getReminderHour(Context context) {
        return prefs(context).getInt(KEY_REMINDER_HOUR, 18);
    }

    public static int getReminderMinute(Context context) {
        return prefs(context).getInt(KEY_REMINDER_MINUTE, 0);
    }

    public static void setReminderTime(Context context, int hour, int minute) {
        prefs(context).edit()
                .putInt(KEY_REMINDER_HOUR, hour)
                .putInt(KEY_REMINDER_MINUTE, minute)
                .apply();
    }

    public static boolean isSmallWeekAlarmEnabled(Context context) {
        return prefs(context).getBoolean(KEY_SMALL_WEEK_ALARM_ENABLED, false);
    }

    public static void setSmallWeekAlarmEnabled(Context context, boolean enabled) {
        prefs(context).edit()
                .putBoolean(KEY_SMALL_WEEK_ALARM_ENABLED, enabled)
                .apply();
    }

    public static boolean isSmallWeekAlarmStrong(Context context) {
        return prefs(context).getBoolean(KEY_SMALL_WEEK_ALARM_STRONG, false);
    }

    public static void setSmallWeekAlarmStrong(Context context, boolean strong) {
        prefs(context).edit()
                .putBoolean(KEY_SMALL_WEEK_ALARM_STRONG, strong)
                .apply();
    }

    public static boolean isSmallWeekAlarmSkipHolidays(Context context) {
        return prefs(context).getBoolean(KEY_SMALL_WEEK_ALARM_SKIP_HOLIDAYS, false);
    }

    public static void setSmallWeekAlarmSkipHolidays(Context context, boolean skipHolidays) {
        prefs(context).edit()
                .putBoolean(KEY_SMALL_WEEK_ALARM_SKIP_HOLIDAYS, skipHolidays)
                .apply();
    }

    public static int getSmallWeekAlarmHour(Context context) {
        return prefs(context).getInt(KEY_SMALL_WEEK_ALARM_HOUR, 8);
    }

    public static int getSmallWeekAlarmMinute(Context context) {
        return prefs(context).getInt(KEY_SMALL_WEEK_ALARM_MINUTE, 30);
    }

    public static void setSmallWeekAlarmTime(Context context, int hour, int minute) {
        prefs(context).edit()
                .putInt(KEY_SMALL_WEEK_ALARM_HOUR, hour)
                .putInt(KEY_SMALL_WEEK_ALARM_MINUTE, minute)
                .apply();
    }

    public static boolean isKeepAliveMonitorEnabled(Context context) {
        return prefs(context).getBoolean(KEY_KEEP_ALIVE_MONITOR_ENABLED, false);
    }

    public static void setKeepAliveMonitorEnabled(Context context, boolean enabled) {
        prefs(context).edit()
                .putBoolean(KEY_KEEP_ALIVE_MONITOR_ENABLED, enabled)
                .apply();
    }

    public static int getKeepAliveIntervalMinutes(Context context) {
        return prefs(context).getInt(KEY_KEEP_ALIVE_INTERVAL_MINUTES, 60);
    }

    public static void setKeepAliveIntervalMinutes(Context context, int minutes) {
        int safeMinutes = Math.max(1, minutes);
        prefs(context).edit()
                .putInt(KEY_KEEP_ALIVE_INTERVAL_MINUTES, safeMinutes)
                .apply();
    }

    public static boolean isForegroundKeepAliveEnabled(Context context) {
        return prefs(context).getBoolean(KEY_FOREGROUND_KEEP_ALIVE_ENABLED, false);
    }

    public static void setForegroundKeepAliveEnabled(Context context, boolean enabled) {
        prefs(context).edit()
                .putBoolean(KEY_FOREGROUND_KEEP_ALIVE_ENABLED, enabled)
                .apply();
    }

    private static SharedPreferences prefs(Context context) {
        return context.getApplicationContext()
                .getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE);
    }
}
