package com.biglittle.weeks;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.TemporalAdjusters;
import java.util.Locale;

public final class ReminderManager {
    private static final String CHANNEL_ID = "friday_week_reminder";
    private static final int ALARM_REQUEST_CODE = 9001;
    private static final int SMALL_WEEK_ALARM_REQUEST_CODE = 9003;
    private static final int KEEP_ALIVE_MONITOR_REQUEST_CODE = 9004;
    private static final int WEEK_NOTIFICATION_ID = 9101;
    private static final int SMALL_WEEK_NOTIFICATION_ID = 9103;
    private static final int KEEP_ALIVE_NOTIFICATION_ID = 9104;
    private static final DateTimeFormatter DAY_FORMATTER = DateTimeFormatter.ofPattern("MM-dd", Locale.CHINA);
    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("HH:mm", Locale.CHINA);
    public static final String EXTRA_SMALL_WEEK_ALARM = "com.biglittle.weeks.EXTRA_SMALL_WEEK_ALARM";
    public static final String EXTRA_KEEP_ALIVE_MONITOR = "com.biglittle.weeks.EXTRA_KEEP_ALIVE_MONITOR";

    private ReminderManager() {
    }

    public static void createChannel(Context context) {
        NotificationChannel channel = new NotificationChannel(
                CHANNEL_ID,
                "周五大小周提醒",
                NotificationManager.IMPORTANCE_DEFAULT
        );
        channel.setDescription("每周五提醒当前是大周还是小周");

        NotificationManager manager = context.getSystemService(NotificationManager.class);
        if (manager != null) {
            manager.createNotificationChannel(channel);
        }
    }

    public static void scheduleNext(Context context) {
        if (!PreferencesStore.isReminderEnabled(context)) {
            cancel(context);
            return;
        }

        AlarmManager alarmManager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (alarmManager == null) {
            return;
        }

        alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                nextFridayMillis(context),
                reminderIntent(context)
        );
    }

    public static void cancel(Context context) {
        AlarmManager alarmManager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (alarmManager != null) {
            alarmManager.cancel(reminderIntent(context));
        }
    }

    public static void scheduleSmallWeekAlarmIfNeeded(Context context) {
        if (!PreferencesStore.isSmallWeekAlarmEnabled(context)) {
            cancelSmallWeekAlarm(context);
            return;
        }

        AlarmManager alarmManager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (alarmManager == null) {
            return;
        }

        long triggerAtMillis = nextSmallWeekAlarmMillis(context);
        PendingIntent operation = smallWeekAlarmIntent(context);
        if (PreferencesStore.isSmallWeekAlarmStrong(context)) {
            Intent showIntent = new Intent(context, MainActivity.class);
            PendingIntent showPendingIntent = PendingIntent.getActivity(
                    context,
                    1,
                    showIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
            );
            AlarmManager.AlarmClockInfo info = new AlarmManager.AlarmClockInfo(triggerAtMillis, showPendingIntent);
            alarmManager.setAlarmClock(info, operation);
        } else {
            alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMillis,
                    operation
            );
        }
    }

    public static void cancelSmallWeekAlarm(Context context) {
        AlarmManager alarmManager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (alarmManager != null) {
            alarmManager.cancel(smallWeekAlarmIntent(context));
        }
    }

    public static void scheduleKeepAliveMonitor(Context context) {
        if (!PreferencesStore.isKeepAliveMonitorEnabled(context)) {
            cancelKeepAliveMonitor(context);
            return;
        }

        AlarmManager alarmManager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (alarmManager == null) {
            return;
        }

        alarmManager.setExactAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                System.currentTimeMillis() + PreferencesStore.getKeepAliveIntervalMinutes(context) * 60L * 1000L,
                keepAliveMonitorIntent(context)
        );
    }

    public static void cancelKeepAliveMonitor(Context context) {
        AlarmManager alarmManager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (alarmManager != null) {
            alarmManager.cancel(keepAliveMonitorIntent(context));
        }
    }

    public static void showNotification(Context context) {
        createChannel(context);

        NotificationManager manager = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager == null) {
            return;
        }

        WeekKind kind = WeekMath.calculate(
                PreferencesStore.getBaseMonday(context),
                PreferencesStore.getBaseKind(context),
                LocalDate.now()
        );

        String title = "周五大小周提醒";
        String text = notificationText(kind);

        Intent openAppIntent = new Intent(context, MainActivity.class);
        PendingIntent openAppPendingIntent = PendingIntent.getActivity(
                context,
                0,
                openAppIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        Notification notification = new Notification.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_stat_calendar)
                .setColor(Color.rgb(25, 103, 210))
                .setContentTitle(title)
                .setContentText(text)
                .setStyle(new Notification.BigTextStyle().bigText(text))
                .setContentIntent(openAppPendingIntent)
                .setAutoCancel(true)
                .build();

        manager.notify(WEEK_NOTIFICATION_ID, notification);
    }

    public static void showSmallWeekAlarmNotification(Context context) {
        createChannel(context);

        NotificationManager manager = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager == null) {
            return;
        }

        Intent openAppIntent = new Intent(context, MainActivity.class);
        PendingIntent openAppPendingIntent = PendingIntent.getActivity(
                context,
                0,
                openAppIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        String text = "今天是小周周六，需要上班，这是你设置的小周自动闹钟。";
        Notification notification = new Notification.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_stat_calendar)
                .setColor(Color.rgb(25, 103, 210))
                .setContentTitle("小周自动闹钟")
                .setContentText(text)
                .setStyle(new Notification.BigTextStyle().bigText(text))
                .setContentIntent(openAppPendingIntent)
                .setAutoCancel(true)
                .build();

        manager.notify(SMALL_WEEK_NOTIFICATION_ID, notification);
    }

    public static void showKeepAliveMonitorNotification(Context context) {
        createChannel(context);

        NotificationManager manager = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager == null) {
            return;
        }

        Intent openAppIntent = new Intent(context, MainActivity.class);
        PendingIntent openAppPendingIntent = PendingIntent.getActivity(
                context,
                0,
                openAppIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        String text = "保活检测通知已触发，应用仍可被系统唤醒。";
        Notification notification = new Notification.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_stat_calendar)
                .setColor(Color.rgb(25, 103, 210))
                .setContentTitle("保活检测")
                .setContentText(text)
                .setStyle(new Notification.BigTextStyle().bigText(text))
                .setContentIntent(openAppPendingIntent)
                .setAutoCancel(true)
                .build();

        manager.notify(KEEP_ALIVE_NOTIFICATION_ID, notification);
    }

    public static String reminderTimeText(Context context) {
        return String.format(
                Locale.CHINA,
                "%02d:%02d",
                PreferencesStore.getReminderHour(context),
                PreferencesStore.getReminderMinute(context)
        );
    }

    public static String smallWeekAlarmTimeText(Context context) {
        return String.format(
                Locale.CHINA,
                "%02d:%02d",
                PreferencesStore.getSmallWeekAlarmHour(context),
                PreferencesStore.getSmallWeekAlarmMinute(context)
        );
    }

    public static String smallWeekAlarmModeText(Context context) {
        return PreferencesStore.isSmallWeekAlarmStrong(context)
                ? "强响铃答题"
                : "通知提醒";
    }

    public static String nextSmallWeekAlarmText(Context context) {
        return formatTriggerTime(nextSmallWeekAlarmMillis(context));
    }

    private static String notificationText(WeekKind kind) {
        if (kind == WeekKind.BIG) {
            return "本周是大周，明天周六可以休息，记得好好放松。";
        }
        return "本周是小周，明天周六要上班，记得提前安排。";
    }

    private static long nextFridayMillis(Context context) {
        LocalDate friday = LocalDate.now().with(TemporalAdjusters.nextOrSame(DayOfWeek.FRIDAY));
        LocalDateTime trigger = friday.atTime(
                PreferencesStore.getReminderHour(context),
                PreferencesStore.getReminderMinute(context)
        );

        if (!trigger.isAfter(LocalDateTime.now())) {
            trigger = trigger.plusWeeks(1);
        }

        return trigger.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
    }

    private static long nextSmallWeekAlarmMillis(Context context) {
        LocalDate today = LocalDate.now();
        LocalDateTime now = LocalDateTime.now();
        int hour = PreferencesStore.getSmallWeekAlarmHour(context);
        int minute = PreferencesStore.getSmallWeekAlarmMinute(context);

        for (int i = 0; i < 56; i++) {
            LocalDate date = today.plusDays(i);
            if (date.getDayOfWeek() != DayOfWeek.SATURDAY) {
                continue;
            }

            WeekKind kind = WeekMath.calculate(
                    PreferencesStore.getBaseMonday(context),
                    PreferencesStore.getBaseKind(context),
                    date
            );
            LocalDateTime candidate = date.atTime(hour, minute);
            if (kind == WeekKind.LITTLE && candidate.isAfter(now)) {
                return candidate.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
            }
        }

        return today.with(TemporalAdjusters.nextOrSame(DayOfWeek.SATURDAY))
                .plusWeeks(2)
                .atTime(hour, minute)
                .atZone(ZoneId.systemDefault())
                .toInstant()
                .toEpochMilli();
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

    private static PendingIntent reminderIntent(Context context) {
        Intent intent = new Intent(context, ReminderAlarmReceiver.class);
        return PendingIntent.getBroadcast(
                context,
                ALARM_REQUEST_CODE,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );
    }

    private static PendingIntent smallWeekAlarmIntent(Context context) {
        Intent intent = new Intent(context, ReminderAlarmReceiver.class);
        intent.putExtra(EXTRA_SMALL_WEEK_ALARM, true);
        return PendingIntent.getBroadcast(
                context,
                SMALL_WEEK_ALARM_REQUEST_CODE,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );
    }

    private static PendingIntent keepAliveMonitorIntent(Context context) {
        Intent intent = new Intent(context, ReminderAlarmReceiver.class);
        intent.putExtra(EXTRA_KEEP_ALIVE_MONITOR, true);
        return PendingIntent.getBroadcast(
                context,
                KEEP_ALIVE_MONITOR_REQUEST_CODE,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );
    }
}
