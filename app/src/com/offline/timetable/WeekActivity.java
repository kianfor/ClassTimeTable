package com.offline.timetable;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.time.LocalDate;
import java.util.List;

/** 全周课表:7 列网格,可选学期内任意周,今天高亮(仅当显示本周时)。 */
public class WeekActivity extends Activity {
    private int selWeek;
    private int currentWeek;
    private int maxWeek;
    private LinearLayout grid;
    private TextView rangeLabel;
    private Button pickBtn, backBtn;
    private List<Course> courses;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_week);
        setTitle("全周课表");

        currentWeek = Prefs.currentWeek(this);
        courses = DbHelper.get(this).all();
        maxWeek = 20;
        for (Course k : courses) maxWeek = Math.max(maxWeek, k.endWeek);
        maxWeek = Math.max(maxWeek, currentWeek);
        selWeek = currentWeek >= 1 ? currentWeek : 1;

        grid = findViewById(R.id.week_grid);
        rangeLabel = findViewById(R.id.week_range);
        pickBtn = findViewById(R.id.btn_pick_week);
        backBtn = findViewById(R.id.btn_back_current);

        findViewById(R.id.btn_prev_week).setOnClickListener(v -> { selWeek = Math.max(1, selWeek - 1); render(); });
        findViewById(R.id.btn_next_week).setOnClickListener(v -> { selWeek = Math.min(maxWeek, selWeek + 1); render(); });
        pickBtn.setOnClickListener(v -> showWeekPicker());
        backBtn.setOnClickListener(v -> { selWeek = currentWeek; render(); });

        render();
    }

    private void showWeekPicker() {
        String[] items = new String[maxWeek];
        for (int i = 0; i < maxWeek; i++) {
            items[i] = "第 " + (i + 1) + " 周" + ((i + 1) == currentWeek ? "(本周)" : "");
        }
        new AlertDialog.Builder(this)
                .setTitle("选择查看周次")
                .setItems(items, (d, which) -> { selWeek = which + 1; render(); })
                .setNegativeButton("取消", null)
                .show();
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density);
    }

    private void render() {
        pickBtn.setText("第 " + selWeek + " 周" + (selWeek == currentWeek ? " · 本周" : "") + " ▾");
        backBtn.setVisibility(selWeek == currentWeek ? View.GONE : View.VISIBLE);

        long start = Prefs.getSemesterStart(this);
        if (start >= 0) {
            LocalDate mon = LocalDate.ofEpochDay(start).plusWeeks(selWeek - 1);
            LocalDate sun = mon.plusDays(6);
            rangeLabel.setText(mon.getMonthValue() + "月" + mon.getDayOfMonth() + "日 – "
                    + sun.getMonthValue() + "月" + sun.getDayOfMonth() + "日");
        } else {
            rangeLabel.setText("未设置开学日期,请先在主页设置");
        }

        grid.removeAllViews();
        if (currentWeek < 1) return;

        String[] dayNames = {"周一", "周二", "周三", "周四", "周五", "周六", "周日"};
        int todayIso = LocalDate.now().getDayOfWeek().getValue();

        for (int day = 1; day <= 7; day++) {
            LinearLayout col = new LinearLayout(this);
            col.setOrientation(LinearLayout.VERTICAL);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(132), LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.rightMargin = dp(8);
            col.setLayoutParams(lp);
            col.setPadding(dp(8), dp(8), dp(8), dp(8));
            boolean isToday = (selWeek == currentWeek && day == todayIso);
            col.setBackgroundColor(isToday ? 0xFFE3F0FC : 0xFFFFFFFF);

            TextView head = new TextView(this);
            head.setText(dayNames[day - 1]);
            head.setTextSize(14);
            head.setTypeface(null, Typeface.BOLD);
            head.setTextColor(isToday ? 0xFF1565C0 : 0xFF455A64);
            head.setGravity(Gravity.CENTER);
            head.setPadding(0, 0, 0, dp(8));
            col.addView(head);

            boolean any = false;
            for (Course k : courses) {
                if (k.dayOfWeek != day || !k.occursInWeek(selWeek)) continue;
                any = true;
                View card = getLayoutInflater().inflate(R.layout.item_week_course, col, false);
                ((TextView) card.findViewById(R.id.wc_time)).setText(Course.fmtMin(k.startMin) + "–" + Course.fmtMin(k.endMin));
                ((TextView) card.findViewById(R.id.wc_name)).setText(k.name);
                TextView loc = card.findViewById(R.id.wc_loc);
                if (k.location.isEmpty()) loc.setVisibility(View.GONE); else loc.setText(k.location);
                TextView wt = card.findViewById(R.id.wc_type);
                if (k.weekType == 0) wt.setVisibility(View.GONE); else wt.setText(k.weekType == 1 ? "单周" : "双周");
                if (isToday) card.setBackgroundColor(0xFFDCEBFb);
                col.addView(card);
            }
            if (!any) {
                TextView e = new TextView(this);
                e.setText("无课");
                e.setTextSize(12);
                e.setTextColor(0xFFB0BEC5);
                e.setGravity(Gravity.CENTER);
                e.setPadding(0, dp(12), 0, 0);
                col.addView(e);
            }
            grid.addView(col);
        }
    }
}
