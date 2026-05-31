package com.biglittle.weeks;

import android.app.Activity;
import android.app.KeyguardManager;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Window;
import android.view.WindowManager;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import java.util.Locale;
import java.util.Random;

public class AlarmRingActivity extends Activity {
    private static final int TOTAL_QUESTIONS = 3;
    private static final long MUTE_TIMEOUT_MILLIS = 30_000L;

    private final Random random = new Random();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable muteExpiredRunnable = new Runnable() {
        @Override
        public void run() {
            muted = false;
            muteButton.setText("静音 30 秒");
            Toast.makeText(AlarmRingActivity.this, "30 秒未输入，已恢复响铃", Toast.LENGTH_SHORT).show();
        }
    };

    private TextView questionText;
    private TextView progressText;
    private EditText answerInput;
    private Button muteButton;
    private Button snoozeButton;

    private int currentAnswer;
    private int solvedCount;
    private boolean muted;
    private boolean lockTaskAttempted;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prepareWindow();
        setContentView(R.layout.activity_alarm_ring);

        questionText = findViewById(R.id.questionText);
        progressText = findViewById(R.id.progressText);
        answerInput = findViewById(R.id.answerInput);
        answerInput.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_SIGNED);
        muteButton = findViewById(R.id.muteButton);
        snoozeButton = findViewById(R.id.snoozeButton);

        findViewById(R.id.submitAnswerButton).setOnClickListener(v -> submitAnswer());
        muteButton.setOnClickListener(v -> muteForThirtySeconds());
        snoozeButton.setOnClickListener(v -> snooze());
        answerInput.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                if (muted) {
                    muteForThirtySeconds();
                }
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });

        Intent serviceIntent = new Intent(this, AlarmSoundService.class);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(serviceIntent);
        } else {
            startService(serviceIntent);
        }
        generateQuestion();
        updateSnoozeButton();
    }

    @Override
    protected void onResume() {
        super.onResume();
        CustomAlarmScheduler.showRingingNotification(this);
        tryStartLockTaskMode();
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacks(muteExpiredRunnable);
        super.onDestroy();
    }

    @Override
    public void onBackPressed() {
        Toast.makeText(this, "答对 3 道题后才能关闭闹钟", Toast.LENGTH_SHORT).show();
    }

    private void prepareWindow() {
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        getWindow().addFlags(
                WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
                        | WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED
                        | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
                        | WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD
        );
        getWindow().setStatusBarColor(getColor(R.color.alarm_bg));
        getWindow().setNavigationBarColor(getColor(R.color.alarm_bg));
        getWindow().getDecorView().setSystemUiVisibility(0);
        setShowWhenLocked(true);
        setTurnScreenOn(true);
    }

    private void generateQuestion() {
        int left = randomTwoDigit();
        int right = randomTwoDigit();
        boolean plus = random.nextBoolean();

        if (!plus && right > left) {
            int temp = left;
            left = right;
            right = temp;
        }

        currentAnswer = plus ? left + right : left - right;
        questionText.setText(String.format(Locale.CHINA, "%d %s %d = ?", left, plus ? "+" : "-", right));
        progressText.setText(String.format(Locale.CHINA, "已完成 %d / %d", solvedCount, TOTAL_QUESTIONS));
        answerInput.setText("");
        answerInput.requestFocus();

        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) {
            imm.showSoftInput(answerInput, InputMethodManager.SHOW_IMPLICIT);
        }
    }

    private void submitAnswer() {
        if (muted) {
            muteForThirtySeconds();
        }

        String value = answerInput.getText().toString().trim();
        if (value.isEmpty()) {
            Toast.makeText(this, "请输入答案", Toast.LENGTH_SHORT).show();
            return;
        }

        int answer;
        try {
            answer = Integer.parseInt(value);
        } catch (NumberFormatException exception) {
            Toast.makeText(this, "答案格式不对", Toast.LENGTH_SHORT).show();
            return;
        }

        if (answer != currentAnswer) {
            Toast.makeText(this, "不对，再算一次", Toast.LENGTH_SHORT).show();
            answerInput.selectAll();
            return;
        }

        solvedCount++;
        if (solvedCount >= TOTAL_QUESTIONS) {
            dismissAlarm();
        } else {
            Toast.makeText(this, "正确，下一题", Toast.LENGTH_SHORT).show();
            generateQuestion();
        }
    }

    private void snooze() {
        int max = CustomAlarmPrefs.getSnoozeMaxCount(this);
        if (!CustomAlarmPrefs.canSnooze(this)) {
            Toast.makeText(this, "稍后次数已用完，闹钟会一直响到答题关闭", Toast.LENGTH_SHORT).show();
            updateSnoozeButton();
            return;
        }

        if (!CustomAlarmScheduler.scheduleSnooze(this)) {
            Toast.makeText(this, "稍后再响未能设置，闹钟继续响", Toast.LENGTH_SHORT).show();
            updateSnoozeButton();
            return;
        }

        int used = CustomAlarmPrefs.incrementSnoozeUsedCount(this);
        stopLockTaskMode();
        stopService(new Intent(this, AlarmSoundService.class));
        Toast.makeText(
                this,
                String.format(Locale.CHINA, "稍后再响已设置（%d/%d）", used, max),
                Toast.LENGTH_SHORT
        ).show();
        finish();
    }

    private void dismissAlarm() {
        stopLockTaskMode();
        stopService(new Intent(this, AlarmSoundService.class));
        CustomAlarmPrefs.resetSnoozeUsedCount(this);
        CustomAlarmScheduler.cancelSnooze(this);
        CustomAlarmScheduler.cancelRingingNotification(this);
        if (CustomAlarmPrefs.isEnabled(this)) {
            CustomAlarmScheduler.scheduleDailyAlarm(this);
        } else {
            CustomAlarmScheduler.cancelAlarmSetNotification(this);
        }
        Toast.makeText(this, "闹钟已关闭", Toast.LENGTH_SHORT).show();
        finish();
    }

    private void updateSnoozeButton() {
        int used = CustomAlarmPrefs.getSnoozeUsedCount(this);
        int max = CustomAlarmPrefs.getSnoozeMaxCount(this);
        if (max <= 0) {
            snoozeButton.setText("不可稍后再响");
            snoozeButton.setEnabled(false);
            return;
        }
        if (used >= max) {
            snoozeButton.setText(String.format(Locale.CHINA, "稍后已用完（%d/%d）", max, max));
            snoozeButton.setEnabled(false);
            return;
        }
        snoozeButton.setText(String.format(Locale.CHINA, "稍后再响（%d/%d）", used, max));
        snoozeButton.setEnabled(true);
    }

    private void muteForThirtySeconds() {
        muted = true;
        Intent intent = new Intent(this, AlarmSoundService.class);
        intent.setAction(AlarmSoundService.ACTION_MUTE_FOR_30_SECONDS);
        startService(intent);
        handler.removeCallbacks(muteExpiredRunnable);
        handler.postDelayed(muteExpiredRunnable, MUTE_TIMEOUT_MILLIS);
        muteButton.setText("已静音，输入续 30 秒");
    }

    private void tryStartLockTaskMode() {
        if (lockTaskAttempted) {
            return;
        }

        KeyguardManager keyguardManager = (KeyguardManager) getSystemService(KEYGUARD_SERVICE);
        if (keyguardManager != null && keyguardManager.isKeyguardLocked()) {
            return;
        }

        try {
            startLockTask();
        } catch (IllegalStateException | SecurityException ignored) {
            // 普通 App 只能尝试屏幕固定；完整禁用 Home 需要设备管理/白名单。
        }
        lockTaskAttempted = true;
    }

    private void stopLockTaskMode() {
        try {
            stopLockTask();
        } catch (IllegalStateException | SecurityException ignored) {
            // The activity may not actually be in lock task mode.
        }
    }

    private int randomTwoDigit() {
        return 10 + random.nextInt(90);
    }
}
