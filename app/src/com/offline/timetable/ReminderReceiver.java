package com.offline.timetable;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** 接收课前 N 分钟闹钟 / 开机广播,弹出通知并滚动补排后续闹钟。 */
public class ReminderReceiver extends BroadcastReceiver {
    public static final String CHANNEL = "class_reminder";

    @Override
    public void onReceive(Context c, Intent intent) {
        String action = intent.getAction();
        if (Intent.ACTION_BOOT_COMPLETED.equals(action)
                || Intent.ACTION_MY_PACKAGE_REPLACED.equals(action)) {
            ReminderScheduler.rescheduleAll(c);
            return;
        }
        if (!ReminderScheduler.ACTION_REMIND.equals(action)) return;

        String name = intent.getStringExtra("name");
        String loc = intent.getStringExtra("location");
        String time = intent.getStringExtra("time");
        String when = intent.getStringExtra("when");
        if (name == null) name = "课程";
        if (time == null) time = "";
        if (when == null) when = time;
        int remindMin = intent.getIntExtra("remindMin", Prefs.getRemindMin(c));
        if (remindMin < 1) remindMin = Prefs.getRemindMin(c);

        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        NotificationChannel ch = new NotificationChannel(CHANNEL, "上课提醒", NotificationManager.IMPORTANCE_HIGH);
        ch.setDescription("每节课上课前定时提醒(提前分钟数可自定义)");
        nm.createNotificationChannel(ch);

        Intent open = new Intent(c, MainActivity.class);
        open.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent tap = PendingIntent.getActivity(c, 0, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        String where = (loc == null || loc.isEmpty()) ? "" : " · " + loc;
        Notification n = new Notification.Builder(c, CHANNEL)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle("上课提醒:" + name)
                .setContentText(remindMin + "分钟后上课 · " + when + where)
                .setStyle(new Notification.BigTextStyle().bigText(
                        name + "\n" + when + " 上课" + where + "\n还有" + remindMin + "分钟开始上课,请做好准备"))
                .setContentIntent(tap)
                .setAutoCancel(true)
                .build();
        nm.notify((int) (System.currentTimeMillis() % 100000), n);

        // 触发后滚动补排未来8天的闹钟
        ReminderScheduler.rescheduleAll(c);
    }
}
