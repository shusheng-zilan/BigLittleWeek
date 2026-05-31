package com.biglittle.weeks;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;

public final class WeekMath {
    private WeekMath() {
    }

    public static LocalDate mondayOf(LocalDate date) {
        return date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    }

    public static WeekKind calculate(LocalDate baseWeekMonday, WeekKind baseKind, LocalDate targetDate) {
        LocalDate baseMonday = mondayOf(baseWeekMonday);
        LocalDate targetMonday = mondayOf(targetDate);
        long weeks = ChronoUnit.WEEKS.between(baseMonday, targetMonday);
        boolean sameAsBase = Math.abs(weeks) % 2 == 0;
        return sameAsBase ? baseKind : baseKind.opposite();
    }
}
