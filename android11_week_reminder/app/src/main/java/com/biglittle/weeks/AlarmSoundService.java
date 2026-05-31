package com.biglittle.weeks;

import android.app.Service;
import android.content.Intent;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;

public class AlarmSoundService extends Service {
    public static final String ACTION_MUTE_FOR_30_SECONDS = "com.biglittle.weeks.ACTION_MUTE_FOR_30_SECONDS";
    private static final long MUTE_TIMEOUT_MILLIS = 30_000L;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable autoResumeSoundRunnable = new Runnable() {
        @Override
        public void run() {
            if (mediaPlayer == null || !mediaPlayer.isPlaying()) {
                startSound();
            }
            CustomAlarmScheduler.showRingingNotification(AlarmSoundService.this);
        }
    };

    private MediaPlayer mediaPlayer;

    @Override
    public void onCreate() {
        super.onCreate();
        CustomAlarmScheduler.createChannel(this);
        startForeground(
                CustomAlarmScheduler.ALARM_RING_NOTIFICATION_ID,
                CustomAlarmScheduler.buildRingingNotification(this)
        );
        startSound();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && ACTION_MUTE_FOR_30_SECONDS.equals(intent.getAction())) {
            muteForThirtySeconds();
            return START_STICKY;
        }

        if (mediaPlayer == null || !mediaPlayer.isPlaying()) {
            startSound();
        }
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        handler.removeCallbacks(autoResumeSoundRunnable);
        stopForeground(true);
        stopSound();
        CustomAlarmScheduler.cancelRingingNotification(this);
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    private void startSound() {
        handler.removeCallbacks(autoResumeSoundRunnable);
        stopSound();
        if (startSoundWithUri(CustomAlarmPrefs.getRingtoneUri(this))) {
            return;
        }

        Uri fallbackUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM);
        if (fallbackUri == null) {
            fallbackUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION);
        }
        startSoundWithUri(fallbackUri);
    }

    private void muteForThirtySeconds() {
        stopSound();
        handler.removeCallbacks(autoResumeSoundRunnable);
        handler.postDelayed(autoResumeSoundRunnable, MUTE_TIMEOUT_MILLIS);
        CustomAlarmScheduler.showMutedNotification(this);
    }

    private boolean startSoundWithUri(Uri uri) {
        if (uri == null) {
            return false;
        }

        MediaPlayer player = null;
        try {
            player = new MediaPlayer();
            player.setDataSource(this, uri);
            player.setAudioAttributes(new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build());
            player.setLooping(true);
            player.prepare();
            player.start();
            mediaPlayer = player;
            return true;
        } catch (Exception ignored) {
            if (player != null) {
                player.release();
            }
            stopSound();
            return false;
        }
    }

    private void stopSound() {
        if (mediaPlayer != null) {
            try {
                mediaPlayer.stop();
            } catch (IllegalStateException ignored) {
                // MediaPlayer may already be stopped.
            }
            mediaPlayer.release();
            mediaPlayer = null;
        }
    }
}
