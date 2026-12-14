package com.offline.timetable;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 纯本地闹钟调度:为未来 WINDOW_DAYS 天内每节课设置“课前15分钟”的系统闹钟。
 * 每次数据/设置变化、开机、通知触发后都会重新调度,不依赖任何服务器。
 */
public class ReminderScheduler {
    public static final String ACTION_REMIND = "com.offline.timetable.REMIND";
    private static final int WINDOW_DAYS = 8;
    private static final int REMIND_BEFORE_MIN = 15;

    private static PendingIntent pi(Context c, int requestCode, Course k, String when, int remindMin) {
        Intent i = new Intent(c, ReminderReceiver.class);
        i.setAction(ACTION_REMIND);
        i.putExtra("name", k.name);
        i.putExtra("location", k.location);
        i.putExtra("time", k.timeText());
        i.putExtra("when", when);
        i.putExtra("remindMin", remindMin);
        return PendingIntent.getBroadcast(c, requestCode, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    public static synchronized void rescheduleAll(Context c) {
        Context app = c.getApplicationContext();
        AlarmManager am = (AlarmManager) app.getSystemService(Context.ALARM_SERVICE);

        // 先取消上一轮登记的所有闹钟
        for (String rec : Prefs.getScheduled(app)) {
            try {
                int code = Integer.parseInt(rec.split("\\|")[0]);
                Intent i = new Intent(app, ReminderReceiver.class);
                i.setAction(ACTION_REMIND);
                PendingIntent old = PendingIntent.getBroadcast(app, code, i,
                        PendingIntent.FLAG_NO_CREATE | PendingIntent.FLAG_IMMUTABLE);
                if (old != null) {
                    if (am != null) am.cancel(old);
                    old.cancel();
                }
            } catch (Exception ignored) { }
        }

        Set<String> records = new HashSet<>();
        long startEpoch = Prefs.getSemesterStart(app);
        if (startEpoch < 0 || am == null) {
            Prefs.setScheduled(app, records);
            return;
        }

        LocalDate today = LocalDate.now();
        List<Course> courses = DbHelper.get(app).all();
        boolean exact = Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms();
        int remindBefore = Prefs.getRemindMin(app);

        for (Course k : courses) {
            for (int off = 0; off < WINDOW_DAYS; off++) {
                LocalDate d = today.plusDays(off);
                if (d.getDayOfWeek().getValue() != k.dayOfWeek) continue;
                if (d.toEpochDay() < startEpoch) continue;
                int week = (int) ((d.toEpochDay() - startEpoch) / 7) + 1;
                if (!k.occursInWeek(week)) continue;

                LocalDateTime classTime = LocalDateTime.of(d, LocalTime.of(k.startMin / 60, k.startMin % 60));
                long trigger = classTime.minusMinutes(remindBefore)
                        .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
                if (trigger <= System.currentTimeMillis()) continue;

                int code = (int) (k.id * 10 + off);
                String when = (off == 0 ? "今天 " : off == 1 ? "明天 " : "") + k.timeText();
                PendingIntent p = pi(app, code, k, when, remindBefore);
                if (exact) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger, p);
                else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger, p);
                records.add(code + "|" + trigger);
            }
        }
        Prefs.setScheduled(app, records);
    }
}
