package com.offline.timetable;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

/** 主页:当前周次 + 今天/明天课程,提供导入/管理/周课表/提醒设置入口。 */
public class MainActivity extends Activity {
    private static final int REQ_IMPORT = 101;

    private TextView weekHeader;
    private TextView todayLabel;
    private TextView emptyView;
    private ListView list;
    private Button btnToday, btnTomorrow;
    private boolean showTomorrow = false;
    private final List<Course> todayCourses = new ArrayList<>();
    private final TodayAdapter adapter = new TodayAdapter();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        weekHeader = findViewById(R.id.week_header);
        todayLabel = findViewById(R.id.today_label);
        emptyView = findViewById(R.id.empty_view);
        list = findViewById(R.id.today_list);
        btnToday = findViewById(R.id.btn_today);
        btnTomorrow = findViewById(R.id.btn_tomorrow);
        list.setAdapter(adapter);
        list.setEmptyView(emptyView);

        btnToday.setOnClickListener(v -> { showTomorrow = false; refresh(); });
        btnTomorrow.setOnClickListener(v -> { showTomorrow = true; refresh(); });
        findViewById(R.id.btn_manage).setOnClickListener(v ->
                startActivity(new Intent(this, ManageActivity.class)));
        findViewById(R.id.btn_import).setOnClickListener(v ->
                CsvImporter.startImport(this, REQ_IMPORT));
        findViewById(R.id.btn_semester).setOnClickListener(v -> showSemesterPicker());
        findViewById(R.id.btn_week).setOnClickListener(v ->
                startActivity(new Intent(this, WeekActivity.class)));
        findViewById(R.id.btn_remind).setOnClickListener(v -> showRemindPicker());
        findViewById(R.id.btn_test).setOnClickListener(v -> sendTestNotification());

        if (Prefs.getSemesterStart(this) < 0) {
            Toast.makeText(this, "请先设置开学日期(第1周的周一)", Toast.LENGTH_LONG).show();
            showSemesterPicker();
        }
        requestNotificationPermission();
    }

    @Override
    protected void onResume() {
        super.onResume();
        refresh();
        ReminderScheduler.rescheduleAll(this);
    }

    private void updateToggle() {
        btnToday.setBackgroundColor(showTomorrow ? 0xFFE3F0FC : 0xFF1565C0);
        btnToday.setTextColor(showTomorrow ? 0xFF1565C0 : 0xFFFFFFFF);
        btnTomorrow.setBackgroundColor(showTomorrow ? 0xFF1565C0 : 0xFFE3F0FC);
        btnTomorrow.setTextColor(showTomorrow ? 0xFFFFFFFF : 0xFF1565C0);
    }

    private void refresh() {
        LocalDate today = LocalDate.now();
        LocalDate displayed = showTomorrow ? today.plusDays(1) : today;
        int week = Prefs.weekOf(this, displayed);
        String[] dayNames = {"周一", "周二", "周三", "周四", "周五", "周六", "周日"};
        String dayName = dayNames[displayed.getDayOfWeek().getValue() - 1];

        if (week == -1) {
            weekHeader.setText("未设置开学日期");
        } else if (week == 0) {
            weekHeader.setText("还未开学");
        } else {
            weekHeader.setText("第 " + week + " 周");
        }
        todayLabel.setText((showTomorrow ? "明天 " : "今天 ") + dayName + " · "
                + displayed.getMonthValue() + "月" + displayed.getDayOfMonth() + "日");

        todayCourses.clear();
        if (week >= 1) {
            for (Course k : DbHelper.get(this).all()) {
                if (k.dayOfWeek == displayed.getDayOfWeek().getValue() && k.occursInWeek(week)) {
                    todayCourses.add(k);
                }
            }
        }
        adapter.notifyDataSetChanged();
        emptyView.setText(week < 1 ? "设置开学日期并导入课表后,这里会显示课程"
                : (showTomorrow ? "明天没有课,好好休息~" : "今天没有课,好好休息~"));
        updateToggle();
    }

    private void showSemesterPicker() {
        long cur = Prefs.getSemesterStart(this);
        LocalDate base = cur >= 0 ? LocalDate.ofEpochDay(cur) : LocalDate.now();
        DatePickerDialog dlg = new DatePickerDialog(this, (view, y, m, d) -> {
            LocalDate picked = LocalDate.of(y, m + 1, d);
            LocalDate monday = picked.with(DayOfWeek.MONDAY);
            Prefs.setSemesterStart(this, monday);
            Toast.makeText(this, "已设置:第1周周一为 " + monday, Toast.LENGTH_LONG).show();
            refresh();
            ReminderScheduler.rescheduleAll(this);
        }, base.getYear(), base.getMonthValue() - 1, base.getDayOfMonth());
        dlg.setTitle("选择开学日期(自动对齐到该周周一)");
        dlg.show();
    }

    private void showRemindPicker() {
        int cur = Prefs.getRemindMin(this);
        final int[] presets = {5, 10, 15, 20, 30, 60};
        String[] opts = new String[presets.length + 1];
        for (int i = 0; i < presets.length; i++) opts[i] = presets[i] + " 分钟";
        opts[presets.length] = "自定义…";
        new AlertDialog.Builder(this)
                .setTitle("课前提醒时间(当前 " + cur + " 分钟)")
                .setItems(opts, (d, which) -> {
                    if (which < presets.length) setRemind(presets[which]);
                    else showCustomRemind();
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void showCustomRemind() {
        EditText et = new EditText(this);
        et.setInputType(InputType.TYPE_CLASS_NUMBER);
        et.setText(String.valueOf(Prefs.getRemindMin(this)));
        new AlertDialog.Builder(this)
                .setTitle("自定义分钟(1–180)")
                .setView(et)
                .setPositiveButton("确定", (d, w) -> {
                    try {
                        int n = Integer.parseInt(et.getText().toString().trim());
                        if (n < 1 || n > 180) {
                            Toast.makeText(this, "请输入 1–180 之间的分钟数", Toast.LENGTH_SHORT).show();
                            return;
                        }
                        setRemind(n);
                    } catch (Exception e) {
                        Toast.makeText(this, "请输入有效数字", Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void setRemind(int n) {
        Prefs.setRemindMin(this, n);
        ReminderScheduler.rescheduleAll(this);
        Toast.makeText(this, "已设为课前 " + n + " 分钟提醒", Toast.LENGTH_SHORT).show();
    }

    private void requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission("android.permission.POST_NOTIFICATIONS") != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 1);
        }
    }

    private void sendTestNotification() {
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        NotificationChannel ch = new NotificationChannel(ReminderReceiver.CHANNEL, "上课提醒", NotificationManager.IMPORTANCE_HIGH);
        nm.createNotificationChannel(ch);
        Intent open = new Intent(this, MainActivity.class);
        PendingIntent tap = PendingIntent.getActivity(this, 0, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification n = new Notification.Builder(this, ReminderReceiver.CHANNEL)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle("上课提醒:测试通知")
                .setContentText("通知功能正常!正式提醒会在每节课前" + Prefs.getRemindMin(this) + "分钟弹出")
                .setContentIntent(tap)
                .setAutoCancel(true)
                .build();
        nm.notify(99999, n);
        Toast.makeText(this, "已发送测试通知,请查看通知栏", Toast.LENGTH_SHORT).show();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_IMPORT && resultCode == RESULT_OK && data != null && data.getData() != null) {
            Uri uri = data.getData();
            try {
                getContentResolver().takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
            } catch (Exception ignored) { }
            CsvImporter.handleImportResult(this, uri);
            refresh();
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (grantResults.length > 0 && grantResults[0] != PackageManager.PERMISSION_GRANTED) {
            Toast.makeText(this, "未授予通知权限,将无法收到上课提醒!可在系统设置中开启", Toast.LENGTH_LONG).show();
        }
    }

    private class TodayAdapter extends BaseAdapter {
        @Override public int getCount() { return todayCourses.size(); }
        @Override public Object getItem(int p) { return todayCourses.get(p); }
        @Override public long getItemId(int p) { return todayCourses.get(p).id; }

        @Override
        public View getView(int p, View convertView, ViewGroup parent) {
            View v = convertView != null ? convertView
                    : getLayoutInflater().inflate(R.layout.item_today, parent, false);
            Course k = todayCourses.get(p);
            ((TextView) v.findViewById(R.id.item_name)).setText(k.name);
            String loc = k.location.isEmpty() ? "" : " · " + k.location;
            ((TextView) v.findViewById(R.id.item_detail)).setText(k.timeText() + loc + " · " + k.weekText());

            TextView status = v.findViewById(R.id.item_status);
            if (showTomorrow) {
                status.setText("明天");
                status.setTextColor(0xFF757575);
            } else {
                int now = LocalTime.now().getHour() * 60 + LocalTime.now().getMinute();
                if (now < k.startMin) {
                    status.setText("未开始");
                    status.setTextColor(0xFF1565C0);
                } else if (now < k.endMin) {
                    status.setText("进行中");
                    status.setTextColor(0xFF2E7D32);
                } else {
                    status.setText("已结束");
                    status.setTextColor(0xFF9E9E9E);
                }
            }
            return v;
        }
    }
}
