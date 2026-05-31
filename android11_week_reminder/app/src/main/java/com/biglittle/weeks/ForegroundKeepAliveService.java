package com.biglittle.weeks;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.os.Build;
import android.os.IBinder;

public class ForegroundKeepAliveService extends Service {
    private static final String CHANNEL_ID = "foreground_keep_alive_channel";
    private static final int NOTIFICATION_ID = 7301;

    public static void startIfEnabled(Context context) {
        if (PreferencesStore.isForegroundKeepAliveEnabled(context)) {
            start(context);
        } else {
            stop(context);
        }
    }

    public static void start(Context context) {
        Intent intent = new Intent(context, ForegroundKeepAliveService.class);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.startForegroundService(intent);
        } else {
            context.startService(intent);
        }
    }

    public static void stop(Context context) {
        context.stopService(new Intent(context, ForegroundKeepAliveService.class));
    }

    @Override
    public void onCreate() {
        super.onCreate();
        createChannel();
        startForeground(NOTIFICATION_ID, buildNotification());
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (!PreferencesStore.isForegroundKeepAliveEnabled(this)) {
            stopSelf();
            return START_NOT_STICKY;
        }

        refreshSchedules();
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        stopForeground(true);
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    private void refreshSchedules() {
        if (PreferencesStore.isReminderEnabled(this)) {
            ReminderManager.scheduleNext(this);
        }
        ReminderManager.cancelSmallWeekAlarm(this);
        HolidayCalendarStore.refreshCurrentAndNextYearAsync(this);
        if (PreferencesStore.isKeepAliveMonitorEnabled(this)) {
            ReminderManager.scheduleKeepAliveMonitor(this);
        }
        if (CustomAlarmPrefs.isEnabled(this)) {
            CustomAlarmScheduler.scheduleDailyAlarm(this);
        }
    }

    private void createChannel() {
        NotificationChannel channel = new NotificationChannel(
                CHANNEL_ID,
                "前台保活",
                NotificationManager.IMPORTANCE_LOW
        );
        channel.setDescription("通过前台服务尽量保持闹钟进程存活");

        NotificationManager manager = getSystemService(NotificationManager.class);
        if (manager != null) {
            manager.createNotificationChannel(channel);
        }
    }

    private Notification buildNotification() {
        Intent openIntent = new Intent(this, MainActivity.class);
        PendingIntent openPendingIntent = PendingIntent.getActivity(
                this,
                0,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        return new Notification.Builder(this, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_stat_calendar)
                .setColor(Color.rgb(25, 103, 210))
                .setContentTitle("闹钟守护中")
                .setContentText("前台保活模式已开启，点此回到大小周闹钟。")
                .setCategory(Notification.CATEGORY_SERVICE)
                .setOngoing(true)
                .setShowWhen(false)
                .setContentIntent(openPendingIntent)
                .build();
    }
}
