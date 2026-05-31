package com.biglittle.weeks;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.util.Log;

public class CustomAlarmReceiver extends BroadcastReceiver {
    private static final String TAG = "CustomAlarmReceiver";

    @Override
    public void onReceive(Context context, Intent intent) {
        boolean fromSnooze = intent != null
                && intent.getBooleanExtra(CustomAlarmScheduler.EXTRA_FROM_SNOOZE, false);
        Log.d(TAG, "Receive custom alarm broadcast, fromSnooze=" + fromSnooze);
        startRinging(context, !fromSnooze);
    }

    public static void startRinging(Context context, boolean resetSnoozeCount) {
        Log.d(TAG, "Start ringing, resetSnoozeCount=" + resetSnoozeCount);
        if (resetSnoozeCount) {
            CustomAlarmPrefs.resetSnoozeUsedCount(context);
        }

        Intent serviceIntent = new Intent(context, AlarmSoundService.class);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.startForegroundService(serviceIntent);
        } else {
            context.startService(serviceIntent);
        }

        CustomAlarmScheduler.showRingingNotification(context);

        Intent ringIntent = new Intent(context, AlarmRingActivity.class);
        ringIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        try {
            context.startActivity(ringIntent);
        } catch (RuntimeException ignored) {
            // The full-screen alarm notification is the Android 10+ friendly fallback.
        }
    }
}
