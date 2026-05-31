package com.biglittle.weeks;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.util.Log;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

public final class CustomAlarmScheduler {
    public static final String EXTRA_FROM_SNOOZE = "com.biglittle.weeks.EXTRA_FROM_SNOOZE";
    public static final int ALARM_RING_NOTIFICATION_ID = 7102;
    public static final String TAG = "CustomAlarmScheduler";

    private static final String STATUS_CHANNEL_ID = "custom_alarm_status_channel";
    private static final String RINGING_CHANNEL_ID = "custom_alarm_ringing_channel";
    private static final int ALARM_REQUEST_CODE = 7001;
    private static final int SNOOZE_REQUEST_CODE = 7002;
    private static final int TEST_ALARM_REQUEST_CODE = 7003;
    private static final int ALARM_SET_NOTIFICATION_ID = 7101;
    private static final DateTimeFormatter DAY_FORMATTER = DateTimeFormatter.ofPattern("MM-dd", Locale.CHINA);
    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("HH:mm", Locale.CHINA);

    private CustomAlarmScheduler() {
    }

    public static void createChannel(Context context) {
        NotificationChannel statusChannel = new NotificationChannel(
                STATUS_CHANNEL_ID,
                "闹钟状态",
                NotificationManager.IMPORTANCE_LOW
        );
        statusChannel.setDescription("闹钟开启后的常驻状态提醒");
        statusChannel.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);

        NotificationChannel ringingChannel = new NotificationChannel(
                RINGING_CHANNEL_ID,
                "闹钟响铃",
                NotificationManager.IMPORTANCE_HIGH
        );
        ringingChannel.setDescription("自定义闹钟响铃和全屏提醒");
        ringingChannel.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
        ringingChannel.enableVibration(true);

        NotificationManager manager = context.getSystemService(NotificationManager.class);
        if (manager != null) {
            manager.createNotificationChannel(statusChannel);
            manager.createNotificationChannel(ringingChannel);
        }
    }

    public static void scheduleDailyAlarm(Context context) {
        if (!CustomAlarmPrefs.isEnabled(context)) {
            Log.d(TAG, "Custom alarm disabled, cancel daily alarm.");
            cancelDailyAlarm(context);
            return;
        }

        AlarmManager alarmManager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (alarmManager == null) {
            Log.w(TAG, "AlarmManager unavailable, cannot schedule custom alarm.");
            return;
        }

        HolidayCalendarStore.refreshCurrentAndNextYearAsync(context);
        long triggerAtMillis = nextAlarmMillis(context);
        Log.d(TAG, "Schedule custom alarm at " + formatTriggerTime(triggerAtMillis)
                + ", smallWeekOnly=" + CustomAlarmPrefs.isSmallWeekOnly(context)
                + ", holidayAdjust=" + CustomAlarmPrefs.isHolidayAdjustEnabled(context));
        scheduleAlarmClock(context, triggerAtMillis, dailyAlarmIntent(context));
        showAlarmSetNotification(context, "闹钟已开启", "下次响铃：" + formatTriggerTime(triggerAtMillis), true);
    }

    public static boolean scheduleSnooze(Context context) {
        if (!CustomAlarmPrefs.canSnooze(context)) {
            Log.d(TAG, "Snooze limit reached, keep ringing. used="
                    + CustomAlarmPrefs.getSnoozeUsedCount(context)
                    + ", max=" + CustomAlarmPrefs.getSnoozeMaxCount(context));
            return false;
        }

        AlarmManager alarmManager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (alarmManager == null) {
            Log.w(TAG, "AlarmManager unavailable, cannot schedule snooze.");
            return false;
        }

        long delayMillis = CustomAlarmPrefs.getSnoozeIntervalMinutes(context) * 60L * 1000L;
        long triggerAtMillis = System.currentTimeMillis() + delayMillis;
        Log.d(TAG, "Schedule snooze alarm at " + formatTriggerTime(triggerAtMillis));
        scheduleAlarmClock(context, triggerAtMillis, snoozeAlarmIntent(context));
        showSnoozeNotification(context, triggerAtMillis);
        return true;
    }

    public static void scheduleTestAlarmInOneMinute(Context context) {
        AlarmManager alarmManager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (alarmManager == null) {
            return;
        }

        long triggerAtMillis = System.currentTimeMillis() + 60_000L;
        Log.d(TAG, "Schedule test alarm at " + formatTriggerTime(triggerAtMillis));
        scheduleAlarmClock(context, triggerAtMillis, testAlarmIntent(context));
        showAlarmSetNotification(context, "测试闹钟已设置", "测试响铃：" + formatTriggerTime(triggerAtMillis), true);
    }

    public static void startRingingNowForTest(Context context) {
        Log.d(TAG, "Start ringing now for test.");
        cancelAlarmSetNotification(context);
        CustomAlarmReceiver.startRinging(context, true);
    }

    public static void cancelDailyAlarm(Context context) {
        AlarmManager alarmManager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (alarmManager != null) {
            alarmManager.cancel(dailyAlarmIntent(context));
        }
        Log.d(TAG, "Cancel daily custom alarm.");
        cancelAlarmSetNotification(context);
    }

    public static void cancelSnooze(Context context) {
        AlarmManager alarmManager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (alarmManager != null) {
            alarmManager.cancel(snoozeAlarmIntent(context));
        }
        Log.d(TAG, "Cancel snooze alarm.");
    }

    public static void cancelTestAlarm(Context context) {
        AlarmManager alarmManager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (alarmManager != null) {
            alarmManager.cancel(testAlarmIntent(context));
        }
        Log.d(TAG, "Cancel test alarm.");
    }

    public static void showAlarmSetNotification(Context context) {
        showAlarmSetNotification(context, "闹钟已设置", "下次响铃：" + nextDailyAlarmText(context), true);
    }

    public static String nextDailyAlarmText(Context context) {
        return formatTriggerTime(nextAlarmMillis(context));
    }

    public static void showAlarmSetNotification(Context context, String title, String text, boolean ongoing) {
        createChannel(context);
        NotificationManager manager = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager == null) {
            return;
        }

        Notification notification = baseNotification(context, STATUS_CHANNEL_ID, openSettingsPendingIntent(context))
                .setContentTitle(title)
                .setContentText(text)
                .setOngoing(ongoing)
                .setAutoCancel(!ongoing)
                .build();

        manager.notify(ALARM_SET_NOTIFICATION_ID, notification);
    }

    private static void showSnoozeNotification(Context context, long triggerAtMillis) {
        createChannel(context);
        NotificationManager manager = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager == null) {
            return;
        }

        PendingIntent openRingIntent = openRingPendingIntent(context);
        Notification notification = baseNotification(context, STATUS_CHANNEL_ID, openRingIntent)
                .setContentTitle("稍后再响已设置")
                .setContentText("再次响铃：" + formatTriggerTime(triggerAtMillis) + "，点此可提前返回答题。")
                .setOngoing(true)
                .setAutoCancel(false)
                .addAction(R.drawable.ic_stat_calendar, "返回答题", openRingIntent)
                .build();

        manager.notify(ALARM_SET_NOTIFICATION_ID, notification);
    }

    public static void cancelAlarmSetNotification(Context context) {
        NotificationManager manager = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager != null) {
            manager.cancel(ALARM_SET_NOTIFICATION_ID);
        }
    }

    public static Notification buildRingingNotification(Context context) {
        return buildRingingNotification(
                context,
                "闹钟响了",
                "点通知返回答题页，答对 3 道题后关闭。"
        );
    }

    public static void showMutedNotification(Context context) {
        NotificationManager manager = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager != null) {
            manager.notify(ALARM_RING_NOTIFICATION_ID, buildRingingNotification(
                    context,
                    "闹钟已静音",
                    "30 秒无输入会自动恢复响铃，点此返回答题。"
            ));
        }
    }

    private static Notification buildRingingNotification(Context context, String title, String text) {
        createChannel(context);

        PendingIntent fullScreenIntent = openRingPendingIntent(context);

        return baseNotification(context, RINGING_CHANNEL_ID, fullScreenIntent)
                .setContentTitle(title)
                .setContentText(text)
                .setCategory(Notification.CATEGORY_ALARM)
                .setOngoing(true)
                .setPriority(Notification.PRIORITY_MAX)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .setFullScreenIntent(fullScreenIntent, true)
                .setContentIntent(fullScreenIntent)
                .addAction(R.drawable.ic_stat_calendar, "返回答题", fullScreenIntent)
                .build();
    }

    public static void showRingingNotification(Context context) {
        NotificationManager manager = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager != null) {
            cancelAlarmSetNotification(context);
            manager.notify(ALARM_RING_NOTIFICATION_ID, buildRingingNotification(context));
        }
    }

    public static void cancelRingingNotification(Context context) {
        NotificationManager manager = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager != null) {
            manager.cancel(ALARM_RING_NOTIFICATION_ID);
        }
    }

    private static Notification.Builder baseNotification(
            Context context,
            String channelId,
            PendingIntent contentIntent
    ) {
        return new Notification.Builder(context, channelId)
                .setSmallIcon(R.drawable.ic_stat_calendar)
                .setColor(Color.rgb(25, 103, 210))
                .setPriority(Notification.PRIORITY_HIGH)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .setShowWhen(true)
                .setContentIntent(contentIntent);
    }

    private static PendingIntent openSettingsPendingIntent(Context context) {
        Intent openIntent = new Intent(context, AlarmSettingsActivity.class);
        return PendingIntent.getActivity(
                context,
                0,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );
    }

    private static PendingIntent openRingPendingIntent(Context context) {
        Intent ringIntent = new Intent(context, AlarmRingActivity.class);
        ringIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        return PendingIntent.getActivity(
                context,
                2,
                ringIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );
    }

    private static void scheduleAlarmClock(Context context, long triggerAtMillis, PendingIntent operation) {
        AlarmManager alarmManager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (alarmManager == null) {
            return;
        }

        Intent showIntent = new Intent(context, AlarmSettingsActivity.class);
        PendingIntent showPendingIntent = PendingIntent.getActivity(
                context,
                1,
                showIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );
        AlarmManager.AlarmClockInfo info = new AlarmManager.AlarmClockInfo(triggerAtMillis, showPendingIntent);
        alarmManager.setAlarmClock(info, operation);
    }

    private static long nextAlarmMillis(Context context) {
        LocalDate today = LocalDate.now();
        LocalDateTime now = LocalDateTime.now();
        int hour = CustomAlarmPrefs.getHour(context);
        int minute = CustomAlarmPrefs.getMinute(context);

        for (int i = 0; i < 370; i++) {
            LocalDate date = today.plusDays(i);
            LocalDateTime target = date.atTime(hour, minute);
            if (!target.isAfter(now)) {
                Log.d(TAG, "Skip candidate " + target + ": already passed.");
                continue;
            }

            boolean smallWeekWorkSaturday = CustomAlarmPrefs.isSmallWeekOnly(context)
                    && isSmallWeekWorkSaturday(context, date);
            boolean scheduleWorkday = isRegularWeekday(date)
                    || smallWeekWorkSaturday
                    || HolidayCalendarStore.isAdjustedWorkday(context, date);
            if (!scheduleWorkday) {
                Log.d(TAG, "Skip candidate " + target
                        + ": not workday, adjusted workday, or enabled little-week Saturday.");
                continue;
            }

            if (HolidayCalendarStore.shouldSkipCustomAlarm(context, date, smallWeekWorkSaturday)) {
                Log.d(TAG, "Skip candidate " + target + ": holiday/rest day.");
                continue;
            }

            Log.d(TAG, "Next custom alarm candidate selected: " + target);
            return target.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
        }

        LocalDateTime fallback = today.plusDays(1).atTime(hour, minute);
        Log.w(TAG, "No eligible custom alarm date found in 370 days, fallback=" + fallback);
        return fallback.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
    }

    private static boolean isSmallWeekWorkSaturday(Context context, LocalDate date) {
        if (date.getDayOfWeek() != DayOfWeek.SATURDAY) {
            return false;
        }

        WeekKind kind = WeekMath.calculate(
                PreferencesStore.getBaseMonday(context),
                PreferencesStore.getBaseKind(context),
                date
        );
        return kind == WeekKind.LITTLE;
    }

    private static boolean isRegularWeekday(LocalDate date) {
        DayOfWeek day = date.getDayOfWeek();
        return day != DayOfWeek.SATURDAY && day != DayOfWeek.SUNDAY;
    }

    private static String formatTriggerTime(long triggerAtMillis) {
        LocalDateTime trigger = LocalDateTime.ofInstant(
                java.time.Instant.ofEpochMilli(triggerAtMillis),
                ZoneId.systemDefault()
        );
        LocalDate today = LocalDate.now();
        LocalDate triggerDate = trigger.toLocalDate();
        String dayText;
        if (triggerDate.equals(today)) {
            dayText = "今天";
        } else if (triggerDate.equals(today.plusDays(1))) {
            dayText = "明天";
        } else {
            dayText = trigger.format(DAY_FORMATTER);
        }
        return dayText + " " + trigger.format(TIME_FORMATTER);
    }

    private static PendingIntent dailyAlarmIntent(Context context) {
        Intent intent = new Intent(context, CustomAlarmReceiver.class);
        intent.putExtra(EXTRA_FROM_SNOOZE, false);
        return PendingIntent.getBroadcast(
                context,
                ALARM_REQUEST_CODE,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );
    }

    private static PendingIntent snoozeAlarmIntent(Context context) {
        Intent intent = new Intent(context, CustomAlarmReceiver.class);
        intent.putExtra(EXTRA_FROM_SNOOZE, true);
        return PendingIntent.getBroadcast(
                context,
                SNOOZE_REQUEST_CODE,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );
    }

    private static PendingIntent testAlarmIntent(Context context) {
        Intent intent = new Intent(context, CustomAlarmReceiver.class);
        intent.putExtra(EXTRA_FROM_SNOOZE, false);
        return PendingIntent.getBroadcast(
                context,
                TEST_ALARM_REQUEST_CODE,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );
    }
}
