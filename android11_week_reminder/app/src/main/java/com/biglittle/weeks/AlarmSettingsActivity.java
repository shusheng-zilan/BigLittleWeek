package com.biglittle.weeks;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.TimePickerDialog;
import android.content.Intent;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputType;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

public class AlarmSettingsActivity extends Activity {
    private static final int REQUEST_RINGTONE = 3001;

    private TextView alarmStatusText;
    private Button alarmTimeButton;
    private Button ringtoneButton;
    private Button snoozeIntervalButton;
    private Button snoozeMaxButton;
    private Switch alarmEnabledSwitch;
    private Switch smallWeekOnlySwitch;
    private Switch holidayAdjustSwitch;
    private boolean refreshing;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_alarm_settings);

        bindViews();
        setupEvents();
        refresh();
    }

    private void bindViews() {
        alarmStatusText = findViewById(R.id.alarmStatusText);
        alarmTimeButton = findViewById(R.id.alarmTimeButton);
        ringtoneButton = findViewById(R.id.ringtoneButton);
        snoozeIntervalButton = findViewById(R.id.snoozeIntervalButton);
        snoozeMaxButton = findViewById(R.id.snoozeMaxButton);
        alarmEnabledSwitch = findViewById(R.id.alarmEnabledSwitch);
        smallWeekOnlySwitch = findViewById(R.id.smallWeekOnlySwitch);
        holidayAdjustSwitch = findViewById(R.id.holidayAdjustSwitch);
    }

    private void setupEvents() {
        findViewById(R.id.backButton).setOnClickListener(v -> finish());
        findViewById(R.id.testCurrentAlarmButton).setOnClickListener(v -> {
            CustomAlarmPrefs.resetSnoozeUsedCount(this);
            CustomAlarmScheduler.scheduleTestAlarmInOneMinute(this);
            Toast.makeText(this, "已设置 1 分钟后测试闹钟", Toast.LENGTH_SHORT).show();
            refresh();
        });
        findViewById(R.id.testRingNowButton).setOnClickListener(v -> {
            CustomAlarmScheduler.startRingingNowForTest(this);
            Toast.makeText(this, "已立即打开响铃测试", Toast.LENGTH_SHORT).show();
        });
        alarmTimeButton.setOnClickListener(v -> showAlarmTimePicker());
        ringtoneButton.setOnClickListener(v -> pickRingtone());
        snoozeIntervalButton.setOnClickListener(v -> showNumberDialog(
                "稍后再响间隔",
                "请输入间隔分钟数",
                CustomAlarmPrefs.getSnoozeIntervalMinutes(this),
                value -> CustomAlarmPrefs.setSnoozeIntervalMinutes(this, value)
        ));
        snoozeMaxButton.setOnClickListener(v -> showNumberDialog(
                "最多稍后次数",
                "请输入最多次数",
                CustomAlarmPrefs.getSnoozeMaxCount(this),
                value -> CustomAlarmPrefs.setSnoozeMaxCount(this, value)
        ));

        alarmEnabledSwitch.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (refreshing) {
                return;
            }

            CustomAlarmPrefs.setEnabled(this, isChecked);
            if (isChecked) {
                CustomAlarmPrefs.resetSnoozeUsedCount(this);
                CustomAlarmScheduler.scheduleDailyAlarm(this);
                Toast.makeText(this, "闹钟已开启", Toast.LENGTH_SHORT).show();
            } else {
                CustomAlarmScheduler.cancelDailyAlarm(this);
                CustomAlarmScheduler.cancelSnooze(this);
                CustomAlarmScheduler.cancelTestAlarm(this);
                Toast.makeText(this, "闹钟已关闭", Toast.LENGTH_SHORT).show();
            }
            refresh();
        });

        smallWeekOnlySwitch.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (refreshing) {
                return;
            }

            CustomAlarmPrefs.setSmallWeekOnly(this, isChecked);
            if (CustomAlarmPrefs.isEnabled(this)) {
                CustomAlarmPrefs.resetSnoozeUsedCount(this);
                CustomAlarmScheduler.scheduleDailyAlarm(this);
            }
            Toast.makeText(
                    this,
                    isChecked ? "小周周六也会响" : "已关闭小周周六响铃",
                    Toast.LENGTH_SHORT
            ).show();
            refresh();
        });

        holidayAdjustSwitch.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (refreshing) {
                return;
            }

            CustomAlarmPrefs.setHolidayAdjustEnabled(this, isChecked);
            if (isChecked) {
                HolidayCalendarStore.refreshCurrentAndNextYearAsync(this);
            }
            if (CustomAlarmPrefs.isEnabled(this)) {
                CustomAlarmPrefs.resetSnoozeUsedCount(this);
                CustomAlarmScheduler.scheduleDailyAlarm(this);
            }
            Toast.makeText(
                    this,
                    isChecked ? "休息日不响，调休照常" : "已关闭法定节假日/调休规则",
                    Toast.LENGTH_SHORT
            ).show();
            refresh();
        });
    }

    private void refresh() {
        refreshing = true;
        boolean enabled = CustomAlarmPrefs.isEnabled(this);
        alarmEnabledSwitch.setChecked(enabled);
        smallWeekOnlySwitch.setChecked(CustomAlarmPrefs.isSmallWeekOnly(this));
        holidayAdjustSwitch.setChecked(CustomAlarmPrefs.isHolidayAdjustEnabled(this));
        alarmTimeButton.setText("响铃时间：" + CustomAlarmPrefs.timeText(this));
        ringtoneButton.setText("铃声：" + CustomAlarmPrefs.getRingtoneTitle(this));
        snoozeIntervalButton.setText("稍后再响：" + CustomAlarmPrefs.getSnoozeIntervalMinutes(this) + " 分钟");
        snoozeMaxButton.setText("最多次数：" + CustomAlarmPrefs.getSnoozeMaxCount(this));
        alarmStatusText.setText(enabled
                ? "自定义闹钟：已开启，" + alarmRuleText() + "，下次 " + CustomAlarmScheduler.nextDailyAlarmText(this)
                : "自定义闹钟：未开启");
        refreshing = false;
    }

    private String alarmRuleText() {
        boolean smallWeekOnly = CustomAlarmPrefs.isSmallWeekOnly(this);
        boolean holidayAdjust = CustomAlarmPrefs.isHolidayAdjustEnabled(this);
        if (smallWeekOnly && holidayAdjust) {
            return "工作日响，小周周六也响，法定休息日不响";
        }
        if (smallWeekOnly) {
            return "工作日响，小周周六也响";
        }
        if (holidayAdjust) {
            return "工作日响，休息日不响，调休照常";
        }
        return "工作日响";
    }

    private void showAlarmTimePicker() {
        TimePickerDialog dialog = new TimePickerDialog(
                this,
                (view, hourOfDay, minute) -> {
                    CustomAlarmPrefs.setTime(this, hourOfDay, minute);
                    if (CustomAlarmPrefs.isEnabled(this)) {
                        CustomAlarmPrefs.resetSnoozeUsedCount(this);
                        CustomAlarmScheduler.scheduleDailyAlarm(this);
                    }
                    refresh();
                },
                CustomAlarmPrefs.getHour(this),
                CustomAlarmPrefs.getMinute(this),
                true
        );
        dialog.setTitle("选择闹钟响铃时间");
        dialog.show();
    }

    private void pickRingtone() {
        Intent intent = new Intent(RingtoneManager.ACTION_RINGTONE_PICKER);
        intent.putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALARM);
        intent.putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, "选择闹钟铃声");
        intent.putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, CustomAlarmPrefs.getRingtoneUri(this));
        startActivityForResult(intent, REQUEST_RINGTONE);
    }

    private void showNumberDialog(String title, String message, int currentValue, NumberSaveAction action) {
        EditText input = new EditText(this);
        input.setInputType(InputType.TYPE_CLASS_NUMBER);
        input.setText(String.valueOf(currentValue));
        input.setSelectAllOnFocus(true);

        new AlertDialog.Builder(this)
                .setTitle(title)
                .setMessage(message)
                .setView(input)
                .setPositiveButton("保存", (dialog, which) -> {
                    String value = input.getText().toString().trim();
                    if (value.isEmpty()) {
                        Toast.makeText(this, "请输入数字", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    try {
                        action.save(Integer.parseInt(value));
                        refresh();
                    } catch (NumberFormatException exception) {
                        Toast.makeText(this, "请输入有效数字", Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("取消", null)
                .show();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQUEST_RINGTONE && resultCode == RESULT_OK && data != null) {
            Uri uri = (Uri) data.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI);
            if (uri != null) {
                CustomAlarmPrefs.setRingtoneUri(this, uri);
            }
            refresh();
        }
    }

    private interface NumberSaveAction {
        void save(int value);
    }
}
