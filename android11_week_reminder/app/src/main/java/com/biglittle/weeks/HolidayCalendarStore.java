package com.biglittle.weeks;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.Locale;

public final class HolidayCalendarStore {
    public static final String TAG = "HolidayCalendarStore";
    private static final String[] API_BASE_URLS = {
            "https://timor.cn",
            "https://timor.tech"
    };
    private static final String FILE_NAME = "holiday_calendar_cache";
    private static final String KEY_YEAR_PREFIX = "year_";
    private static final String KEY_UPDATED_PREFIX = "updated_";
    private static final String KEY_ATTEMPT_PREFIX = "attempt_";
    private static final String KEY_ATTEMPT_MONTH_PREFIX = "attempt_month_";
    private static final String KEY_COVERED_MONTH_PREFIX = "covered_month_";
    private static final long MISSING_CACHE_RETRY_MILLIS = 24L * 60L * 60L * 1000L;
    private static final Object REFRESH_LOCK = new Object();
    private static boolean refreshRunning;

    private HolidayCalendarStore() {
    }

    public static void refreshCurrentAndNextYearAsync(Context context) {
        if (!CustomAlarmPrefs.isHolidayAdjustEnabled(context)) {
            Log.d(TAG, "Holiday adjust disabled, skip Timor refresh.");
            return;
        }

        Context appContext = context.getApplicationContext();
        synchronized (REFRESH_LOCK) {
            if (refreshRunning) {
                Log.d(TAG, "Holiday refresh already running, skip duplicate request.");
                return;
            }
            refreshRunning = true;
        }

        new Thread(() -> {
            try {
                int year = LocalDate.now().getYear();
                Log.d(TAG, "Start Timor holiday refresh, years=" + year + "," + (year + 1));
                boolean updated = fetchYearIfNeeded(appContext, year);
                updated = fetchYearIfNeeded(appContext, year + 1) || updated;
                if (updated && CustomAlarmPrefs.isEnabled(appContext)) {
                    Log.d(TAG, "Holiday cache updated, reschedule custom alarm.");
                    CustomAlarmScheduler.scheduleDailyAlarm(appContext);
                } else {
                    Log.d(TAG, "Holiday refresh finished, updated=" + updated);
                }
            } finally {
                synchronized (REFRESH_LOCK) {
                    refreshRunning = false;
                }
            }
        }).start();
    }

    public static boolean shouldSkipCustomAlarm(Context context, LocalDate date) {
        return shouldSkipCustomAlarm(context, date, false);
    }

    public static boolean shouldSkipCustomAlarm(
            Context context,
            LocalDate date,
            boolean keepOrdinarySaturdayWorkday
    ) {
        if (!CustomAlarmPrefs.isHolidayAdjustEnabled(context)) {
            return false;
        }

        JSONObject entry = holidayEntry(context, date);
        if (entry == null) {
            Log.d(TAG, "No cached holiday entry for " + date + ", do not skip.");
            return false;
        }

        boolean holiday = entry.optBoolean("holiday", false);
        boolean ordinarySaturday = keepOrdinarySaturdayWorkday
                && holiday
                && isOrdinarySaturday(entry, date);
        if (ordinarySaturday) {
            Log.d(TAG, "Holiday cache hit for " + date
                    + ", ordinary Saturday is kept as workday by small-week policy"
                    + ", name=" + entry.optString("name", "")
                    + ", wage=" + entry.optInt("wage", 0)
                    + ", decision=ring small-week Saturday");
            return false;
        }

        Log.d(TAG, "Holiday cache hit for " + date
                + ", holiday=" + holiday
                + ", name=" + entry.optString("name", "")
                + ", wage=" + entry.optInt("wage", 0)
                + ", decision=" + (holiday ? "skip rest day" : "ring work/adjusted day"));
        return holiday;
    }

    public static boolean isAdjustedWorkday(Context context, LocalDate date) {
        if (!CustomAlarmPrefs.isHolidayAdjustEnabled(context)) {
            return false;
        }

        JSONObject entry = holidayEntry(context, date);
        if (entry == null) {
            return false;
        }

        boolean adjustedWorkday = !entry.optBoolean("holiday", true);
        if (adjustedWorkday) {
            Log.d(TAG, "Holiday cache marks " + date
                    + " as adjusted workday, allow alarm candidate.");
        }
        return adjustedWorkday;
    }

    private static boolean isOrdinarySaturday(JSONObject entry, LocalDate date) {
        if (date.getDayOfWeek() != DayOfWeek.SATURDAY) {
            return false;
        }

        if (entry.optInt("wage", 0) >= 3) {
            return false;
        }

        String name = entry.optString("name", "").trim();
        if (name.contains("节") || name.contains("假")) {
            return false;
        }

        return name.isEmpty()
                || name.contains("周六")
                || name.contains("星期六")
                || name.contains("周末")
                || name.contains("休息日");
    }

    private static JSONObject holidayEntry(Context context, LocalDate date) {
        String value = prefs(context).getString(KEY_YEAR_PREFIX + date.getYear(), null);
        if (value == null || value.trim().isEmpty()) {
            Log.d(TAG, "No holiday cache for year " + date.getYear() + ".");
            return null;
        }

        try {
            JSONObject holidays = new JSONObject(value);
            String key = String.format(Locale.CHINA, "%02d-%02d", date.getMonthValue(), date.getDayOfMonth());
            return holidays.optJSONObject(key);
        } catch (Exception exception) {
            Log.w(TAG, "Failed to parse holiday cache for " + date + ".", exception);
            return null;
        }
    }

    private static boolean fetchYearIfNeeded(Context context, int year) {
        SharedPreferences prefs = prefs(context);
        String cacheKey = KEY_YEAR_PREFIX + year;
        String updatedKey = KEY_UPDATED_PREFIX + year;
        String attemptKey = KEY_ATTEMPT_PREFIX + year;
        String attemptMonthKey = KEY_ATTEMPT_MONTH_PREFIX + year;
        String coveredMonthKey = KEY_COVERED_MONTH_PREFIX + year;
        String currentMonth = currentMonthKey();
        String coveredMonth = prefs.getString(coveredMonthKey, "");
        String cached = prefs.getString(cacheKey, null);
        boolean usableCache = hasUsableYearCache(cached);
        if (usableCache && currentMonth.equals(coveredMonth)) {
            Log.d(TAG, "Timor cache JSON exists for year " + year
                    + " and is covered in " + currentMonth + ", skip network.");
            return false;
        }

        long now = System.currentTimeMillis();
        long attemptedAt = prefs.getLong(attemptKey, 0L);
        String attemptedMonth = prefs.getString(attemptMonthKey, "");
        if (usableCache && coveredMonth.trim().isEmpty()) {
            prefs.edit()
                    .putString(coveredMonthKey, currentMonth)
                    .apply();
            Log.d(TAG, "Timor cache JSON exists for year " + year
                    + "; mark " + currentMonth + " as covered and skip network.");
            return false;
        }
        if (usableCache && currentMonth.equals(attemptedMonth)) {
            Log.d(TAG, "Timor cache JSON exists for year " + year
                    + ", monthly network already attempted in " + currentMonth + ", skip retry.");
            return false;
        }
        if (!usableCache && attemptedAt > 0L && now - attemptedAt < MISSING_CACHE_RETRY_MILLIS) {
            Log.d(TAG, "No usable Timor cache for year " + year
                    + ", but network was attempted within 24h, skip retry.");
            return false;
        }

        try {
            prefs.edit()
                    .putLong(attemptKey, now)
                    .putString(attemptMonthKey, currentMonth)
                    .apply();
            Log.d(TAG, usableCache
                    ? "Timor monthly refresh due for year " + year + ", fetch network."
                    : "Timor cache missing/broken for year " + year + ", fetch network.");
            JSONObject holidays = fetchYear(year);
            prefs.edit()
                    .putString(cacheKey, holidays.toString())
                    .putLong(updatedKey, System.currentTimeMillis())
                    .putString(coveredMonthKey, currentMonth)
                    .apply();
            Log.d(TAG, "Timor fetch success for year " + year + ", entries=" + holidays.length());
            return true;
        } catch (Exception exception) {
            Log.w(TAG, "Timor fetch failed for year " + year + ".", exception);
            return false;
        }
    }

    private static String currentMonthKey() {
        LocalDate now = LocalDate.now();
        return String.format(Locale.US, "%04d-%02d", now.getYear(), now.getMonthValue());
    }

    private static boolean hasUsableYearCache(String value) {
        if (value == null || value.trim().isEmpty()) {
            return false;
        }

        try {
            return new JSONObject(value).length() > 0;
        } catch (Exception exception) {
            Log.w(TAG, "Stored Timor cache JSON is broken, will refresh when allowed.", exception);
            return false;
        }
    }

    private static JSONObject fetchYear(int year) throws Exception {
        Exception lastException = null;
        for (String baseUrl : API_BASE_URLS) {
            try {
                return fetchYearFromBaseUrl(baseUrl, year);
            } catch (Exception exception) {
                lastException = exception;
                Log.w(TAG, "Timor fetch failed via " + baseUrl + " for year " + year + ".", exception);
            }
        }
        throw lastException == null
                ? new IllegalStateException("No Timor API base URL configured")
                : lastException;
    }

    private static JSONObject fetchYearFromBaseUrl(String baseUrl, int year) throws Exception {
        URL url = new URL(String.format(
                Locale.US,
                "%s/api/holiday/year/%d/?type=Y&week=Y",
                baseUrl,
                year
        ));
        Log.d(TAG, "Request Timor API: " + url);
        HttpURLConnection connection = (HttpURLConnection) url.openConnection();
        connection.setRequestMethod("GET");
        connection.setRequestProperty("User-Agent", "BigLittleWeeksAlarm/1.1 Android");
        connection.setRequestProperty("Accept", "application/json");
        connection.setConnectTimeout(8000);
        connection.setReadTimeout(8000);

        try {
            int responseCode = connection.getResponseCode();
            InputStream input = responseCode >= 200 && responseCode < 300
                    ? connection.getInputStream()
                    : connection.getErrorStream();
            String body = readAll(input);
            if (responseCode < 200 || responseCode >= 300) {
                Log.w(TAG, "Timor HTTP error " + responseCode + ", body=" + shortBody(body));
                throw new IllegalStateException("Holiday API response code: " + responseCode);
            }

            JSONObject response = new JSONObject(body);
            if (response.optInt("code", -1) != 0) {
                Log.w(TAG, "Timor business error " + response.optInt("code", -1) + ", body=" + shortBody(body));
                throw new IllegalStateException("Holiday API business code: " + response.optInt("code", -1));
            }

            JSONObject holidays = response.optJSONObject("holiday");
            if (holidays == null) {
                throw new IllegalStateException("Holiday API response missing holiday object");
            }
            return holidays;
        } finally {
            connection.disconnect();
        }
    }

    private static String shortBody(String body) {
        if (body == null) {
            return "";
        }
        int maxLength = 300;
        return body.length() <= maxLength ? body : body.substring(0, maxLength) + "...";
    }

    private static String readAll(InputStream input) throws Exception {
        if (input == null) {
            return "";
        }

        StringBuilder builder = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(input, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                builder.append(line);
            }
        }
        return builder.toString();
    }

    private static SharedPreferences prefs(Context context) {
        return context.getApplicationContext()
                .getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE);
    }
}
