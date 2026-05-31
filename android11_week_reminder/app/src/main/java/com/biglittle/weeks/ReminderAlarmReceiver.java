package com.biglittle.weeks;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class ReminderAlarmReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        boolean smallWeekAlarm = intent != null
                && intent.getBooleanExtra(ReminderManager.EXTRA_SMALL_WEEK_ALARM, false);
        boolean keepAliveMonitor = intent != null
                && intent.getBooleanExtra(ReminderManager.EXTRA_KEEP_ALIVE_MONITOR, false);

        if (keepAliveMonitor) {
            ReminderManager.showKeepAliveMonitorNotification(context);
            ReminderManager.scheduleKeepAliveMonitor(context);
            return;
        }

        if (smallWeekAlarm) {
            ReminderManager.showSmallWeekAlarmNotification(context);
            ReminderManager.scheduleSmallWeekAlarmIfNeeded(context);
            return;
        }

        ReminderManager.showNotification(context);
        ReminderManager.scheduleNext(context);
    }
}
