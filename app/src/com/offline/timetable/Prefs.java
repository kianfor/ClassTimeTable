package com.offline.timetable;

import android.content.Context;
import android.content.SharedPreferences;

import java.time.LocalDate;
import java.util.HashSet;
import java.util.Set;

/** 设置与闹钟调度记录。 */
public class Prefs {
    private static SharedPreferences sp(Context c) {
        return c.getApplicationContext().getSharedPreferences("settings", Context.MODE_PRIVATE);
    }

    /** 第1周周一的 epochDay;-1 表示未设置 */
    public static long getSemesterStart(Context c) {
        return sp(c).getLong("semester_start", -1);
    }

    public static void setSemesterStart(Context c, LocalDate d) {
        sp(c).edit().putLong("semester_start", d.toEpochDay()).apply();
    }

    /** -1=未设置开学日期,0=还未开学,>=1=当前周次 */
    public static int currentWeek(Context c) {
        long s = getSemesterStart(c);
        if (s < 0) return -1;
        long diff = LocalDate.now().toEpochDay() - s;
        if (diff < 0) return 0;
        return (int) (diff / 7) + 1;
    }

    /** 某日期属于第几周;-1=未设置开学日期,0=该日期在开学前 */
    public static int weekOf(Context c, LocalDate d) {
        long s = getSemesterStart(c);
        if (s < 0) return -1;
        long diff = d.toEpochDay() - s;
        if (diff < 0) return 0;
        return (int) (diff / 7) + 1;
    }

    /** 课前提醒提前分钟数,默认15,范围1–180 */
    public static int getRemindMin(Context c) {
        int n = sp(c).getInt("remind_min", 15);
        return n < 1 || n > 180 ? 15 : n;
    }

    public static void setRemindMin(Context c, int n) {
        sp(c).edit().putInt("remind_min", n).apply();
    }

    public static Set<String> getScheduled(Context c) {
        return new HashSet<>(sp(c).getStringSet("scheduled", new HashSet<String>()));
    }

    public static void setScheduled(Context c, Set<String> s) {
        sp(c).edit().putStringSet("scheduled", s).apply();
    }
}
