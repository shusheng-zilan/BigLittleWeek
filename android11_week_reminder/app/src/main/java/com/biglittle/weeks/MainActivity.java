package com.biglittle.weeks;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.PowerManager;
import android.provider.Settings;
import android.text.InputType;
import android.widget.Button;
import android.widget.EditText;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

public class MainActivity extends Activity {
    private final DateTimeFormatter dateFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd", Locale.CHINA);

    private TextView todayText;
    private TextView currentWeekText;
    private TextView nextWeekText;
    private TextView reminderStatusText;
    private TextView keepAliveMonitorStatusText;
    private TextView customAlarmStatusText;
    private TextView foregroundKeepAliveStatusText;
    private Button baseDateButton;
    private Button reminderTimeButton;
    private Button keepAliveIntervalButton;
    private Button keepAliveMonitorButton;
    private Button alarmSettingsButton;
    private RadioButton bigRadio;
    private RadioButton littleRadio;
    private Switch reminderSwitch;
    private Switch foregroundKeepAliveSwitch;
    private boolean refreshing;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        bindViews();
        ReminderManager.createChannel(this);
        ReminderManager.cancelSmallWeekAlarm(this);
        ForegroundKeepAliveService.startIfEnabled(this);
        HolidayCalendarStore.refreshCurrentAndNextYearAsync(this);
        setupEvents();
        refresh();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (customAlarmStatusText != null) {
            refresh();
        }
    }

    private void bindViews() {
        todayText = findViewById(R.id.todayText);
        currentWeekText = findViewById(R.id.currentWeekText);
        nextWeekText = findViewById(R.id.nextWeekText);
        reminderStatusText = findViewById(R.id.reminderStatusText);
        keepAliveMonitorStatusText = findViewById(R.id.keepAliveMonitorStatusText);
        customAlarmStatusText = findViewById(R.id.customAlarmStatusText);
        foregroundKeepAliveStatusText = findViewById(R.id.foregroundKeepAliveStatusText);
        baseDateButton = findViewById(R.id.baseDateButton);
        reminderTimeButton = findViewById(R.id.reminderTimeButton);
        keepAliveIntervalButton = findViewById(R.id.keepAliveIntervalButton);
        keepAliveMonitorButton = findViewById(R.id.keepAliveMonitorButton);
        alarmSettingsButton = findViewById(R.id.alarmSettingsButton);
        bigRadio = findViewById(R.id.bigRadio);
        littleRadio = findViewById(R.id.littleRadio);
        reminderSwitch = findViewById(R.id.reminderSwitch);
        foregroundKeepAliveSwitch = findViewById(R.id.foregroundKeepAliveSwitch);
    }

    private void setupEvents() {
        baseDateButton.setOnClickListener(v -> showDatePicker());
        reminderTimeButton.setOnClickListener(v -> showTimePicker());

        RadioGroup baseKindGroup = findViewById(R.id.baseKindGroup);
        baseKindGroup.setOnCheckedChangeListener((group, checkedId) -> {
            if (refreshing) {
                return;
            }

            if (checkedId == R.id.bigRadio) {
                PreferencesStore.setBaseKind(this, WeekKind.BIG);
            } else if (checkedId == R.id.littleRadio) {
                PreferencesStore.setBaseKind(this, WeekKind.LITTLE);
            }

            refresh();
            scheduleIfNeeded();
            if (CustomAlarmPrefs.isEnabled(this)) {
                CustomAlarmScheduler.scheduleDailyAlarm(this);
            }
        });

        reminderSwitch.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (refreshing) {
                return;
            }

            PreferencesStore.setReminderEnabled(this, isChecked);
            if (isChecked) {
                ReminderManager.scheduleNext(this);
                Toast.makeText(this, "已开启周五提醒", Toast.LENGTH_SHORT).show();
            } else {
                ReminderManager.cancel(this);
                Toast.makeText(this, "已关闭周五提醒", Toast.LENGTH_SHORT).show();
            }
            refresh();
        });

        keepAliveIntervalButton.setOnClickListener(v -> showKeepAliveIntervalDialog());
        keepAliveMonitorButton.setOnClickListener(v -> toggleKeepAliveMonitor());
        foregroundKeepAliveSwitch.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (refreshing) {
                return;
            }

            PreferencesStore.setForegroundKeepAliveEnabled(this, isChecked);
            if (isChecked) {
                ForegroundKeepAliveService.start(this);
                Toast.makeText(this, "已开启前台保活模式", Toast.LENGTH_SHORT).show();
            } else {
                ForegroundKeepAliveService.stop(this);
                Toast.makeText(this, "已关闭前台保活模式", Toast.LENGTH_SHORT).show();
            }
            refresh();
        });
        alarmSettingsButton.setOnClickListener(v -> startActivity(new Intent(this, AlarmSettingsActivity.class)));

        Button batteryButton = findViewById(R.id.batterySettingButton);
        batteryButton.setOnClickListener(v -> requestIgnoreBatteryOptimizations());
    }

    private void refresh() {
        refreshing = true;

        LocalDate today = LocalDate.now();
        LocalDate baseMonday = PreferencesStore.getBaseMonday(this);
        WeekKind baseKind = PreferencesStore.getBaseKind(this);
        WeekKind currentKind = WeekMath.calculate(baseMonday, baseKind, today);
        WeekKind nextKind = WeekMath.calculate(baseMonday, baseKind, today.plusWeeks(1));
        boolean enabled = PreferencesStore.isReminderEnabled(this);
        boolean keepAliveMonitorEnabled = PreferencesStore.isKeepAliveMonitorEnabled(this);
        boolean customAlarmEnabled = CustomAlarmPrefs.isEnabled(this);
        boolean foregroundKeepAliveEnabled = PreferencesStore.isForegroundKeepAliveEnabled(this);

        todayText.setText("今天：" + today.format(dateFormatter));
        currentWeekText.setText("本周：" + currentKind.getLabel());
        nextWeekText.setText("下周：" + nextKind.getLabel());
        baseDateButton.setText(baseMonday.format(dateFormatter));
        reminderTimeButton.setText(ReminderManager.reminderTimeText(this));
        reminderSwitch.setChecked(enabled);
        foregroundKeepAliveSwitch.setChecked(foregroundKeepAliveEnabled);
        keepAliveMonitorButton.setText(keepAliveMonitorEnabled
                ? "关闭保活检测"
                : "开启保活检测");
        keepAliveIntervalButton.setText("间隔：" + PreferencesStore.getKeepAliveIntervalMinutes(this) + " 分钟");

        if (baseKind == WeekKind.BIG) {
            bigRadio.setChecked(true);
        } else {
            littleRadio.setChecked(true);
        }

        reminderStatusText.setText(enabled
                ? "周五提醒：已开启，" + ReminderManager.reminderTimeText(this)
                : "周五提醒：未开启");
        customAlarmStatusText.setText(customAlarmEnabled
                ? "自定义闹钟：已开启，下次 " + CustomAlarmScheduler.nextDailyAlarmText(this)
                : "自定义闹钟：未开启");
        keepAliveMonitorStatusText.setText(keepAliveMonitorEnabled
                ? "保活检测：已开启，每 " + PreferencesStore.getKeepAliveIntervalMinutes(this) + " 分钟发送一条通知"
                : "保活检测：未开启");
        foregroundKeepAliveStatusText.setText(foregroundKeepAliveEnabled
                ? "前台保活：已开启，通知栏会常驻“闹钟守护中”"
                : "前台保活：未开启");

        refreshing = false;
    }

    private void showDatePicker() {
        LocalDate baseMonday = PreferencesStore.getBaseMonday(this);
        DatePickerDialog dialog = new DatePickerDialog(
                this,
                (view, year, month, dayOfMonth) -> {
                    PreferencesStore.setBaseDate(this, LocalDate.of(year, month + 1, dayOfMonth));
                    refresh();
                    scheduleIfNeeded();
                    if (CustomAlarmPrefs.isEnabled(this)) {
                        CustomAlarmScheduler.scheduleDailyAlarm(this);
                    }
                },
                baseMonday.getYear(),
                baseMonday.getMonthValue() - 1,
                baseMonday.getDayOfMonth()
        );
        dialog.setTitle("选择基准周内任意一天");
        dialog.show();
    }

    private void showTimePicker() {
        TimePickerDialog dialog = new TimePickerDialog(
                this,
                (view, hourOfDay, minute) -> {
                    PreferencesStore.setReminderTime(this, hourOfDay, minute);
                    refresh();
                    scheduleIfNeeded();
                },
                PreferencesStore.getReminderHour(this),
                PreferencesStore.getReminderMinute(this),
                true
        );
        dialog.setTitle("选择周五提醒时间");
        dialog.show();
    }

    private void scheduleIfNeeded() {
        if (PreferencesStore.isReminderEnabled(this)) {
            ReminderManager.scheduleNext(this);
        }
    }

    private void toggleKeepAliveMonitor() {
        boolean nextEnabled = !PreferencesStore.isKeepAliveMonitorEnabled(this);
        PreferencesStore.setKeepAliveMonitorEnabled(this, nextEnabled);
        if (nextEnabled) {
            ReminderManager.scheduleKeepAliveMonitor(this);
            Toast.makeText(this, "已开启保活检测", Toast.LENGTH_SHORT).show();
        } else {
            ReminderManager.cancelKeepAliveMonitor(this);
            Toast.makeText(this, "已关闭保活检测", Toast.LENGTH_SHORT).show();
        }
        refresh();
    }

    private void showKeepAliveIntervalDialog() {
        EditText input = new EditText(this);
        input.setInputType(InputType.TYPE_CLASS_NUMBER);
        input.setText(String.valueOf(PreferencesStore.getKeepAliveIntervalMinutes(this)));
        input.setSelectAllOnFocus(true);

        new AlertDialog.Builder(this)
                .setTitle("保活检测间隔")
                .setMessage("请输入间隔分钟数")
                .setView(input)
                .setPositiveButton("保存", (dialog, which) -> {
                    String value = input.getText().toString().trim();
                    if (value.isEmpty()) {
                        Toast.makeText(this, "请输入分钟数", Toast.LENGTH_SHORT).show();
                        return;
                    }

                    try {
                        int minutes = Integer.parseInt(value);
                        PreferencesStore.setKeepAliveIntervalMinutes(this, minutes);
                        if (PreferencesStore.isKeepAliveMonitorEnabled(this)) {
                            ReminderManager.scheduleKeepAliveMonitor(this);
                        }
                        refresh();
                    } catch (NumberFormatException exception) {
                        Toast.makeText(this, "请输入有效分钟数", Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void requestIgnoreBatteryOptimizations() {
        PowerManager powerManager = (PowerManager) getSystemService(POWER_SERVICE);
        if (powerManager != null && powerManager.isIgnoringBatteryOptimizations(getPackageName())) {
            Toast.makeText(this, "当前已忽略电池优化", Toast.LENGTH_SHORT).show();
            return;
        }

        Intent intent = new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS);
        intent.setData(Uri.parse("package:" + getPackageName()));
        startActivity(intent);
    }
}
