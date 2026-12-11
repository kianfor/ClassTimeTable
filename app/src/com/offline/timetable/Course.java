package com.offline.timetable;

import java.util.Locale;

/** 一门课程的数据模型。dayOfWeek: 1=周一 ... 7=周日;weekType: 0=每周 1=单周 2=双周 */
public class Course {
    public long id = -1;
    public String name = "";
    public String location = "";
    public int dayOfWeek;
    public int startMin; // 从 00:00 起的分钟数
    public int endMin;
    public int startWeek;
    public int endWeek;
    public int weekType;

    public static String fmtMin(int m) {
        return String.format(Locale.CHINA, "%02d:%02d", m / 60, m % 60);
    }

    public String timeText() {
        return fmtMin(startMin) + "-" + fmtMin(endMin);
    }

    public String weekText() {
        String t = weekType == 1 ? "单周" : weekType == 2 ? "双周" : "每周";
        return "第" + startWeek + "-" + endWeek + "周·" + t;
    }

    public String dayText() {
        String[] names = {"周一", "周二", "周三", "周四", "周五", "周六", "周日"};
        return names[dayOfWeek - 1];
    }

    public boolean occursInWeek(int w) {
        if (w < startWeek || w > endWeek) return false;
        if (weekType == 1) return w % 2 == 1;
        if (weekType == 2) return w % 2 == 0;
        return true;
    }

    public static int parseTime(String s) {
        String[] p = s.trim().split(":");
        int h = Integer.parseInt(p[0].trim());
        int m = p.length > 1 ? Integer.parseInt(p[1].trim()) : 0;
        if (h < 0 || h > 23 || m < 0 || m > 59) throw new IllegalArgumentException("时间格式错误: " + s);
        return h * 60 + m;
    }
}
