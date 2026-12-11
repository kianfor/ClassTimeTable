package com.offline.timetable;

import android.app.Activity;
import android.app.TimePickerDialog;
import android.os.Bundle;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.Toast;

/** 添加/编辑课程表单。 */
public class EditCourseActivity extends Activity {
    private long id = -1;
    private int startMin = 8 * 60;
    private int endMin = 9 * 60 + 40;

    private EditText etName, etLocation, etStartWeek, etEndWeek;
    private Spinner spDay, spWeekType;
    private Button btnStart, btnEnd;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_edit);
        id = getIntent().getLongExtra("id", -1);
        setTitle(id < 0 ? "添加课程" : "编辑课程");

        etName = findViewById(R.id.et_name);
        etLocation = findViewById(R.id.et_location);
        etStartWeek = findViewById(R.id.et_start_week);
        etEndWeek = findViewById(R.id.et_end_week);
        spDay = findViewById(R.id.sp_day);
        spWeekType = findViewById(R.id.sp_week_type);
        btnStart = findViewById(R.id.btn_start_time);
        btnEnd = findViewById(R.id.btn_end_time);

        String[] days = {"周一", "周二", "周三", "周四", "周五", "周六", "周日"};
        spDay.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, days));
        String[] types = {"每周", "单周", "双周"};
        spWeekType.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, types));

        if (id >= 0) {
            for (Course k : DbHelper.get(this).all()) {
                if (k.id == id) {
                    etName.setText(k.name);
                    etLocation.setText(k.location);
                    etStartWeek.setText(String.valueOf(k.startWeek));
                    etEndWeek.setText(String.valueOf(k.endWeek));
                    spDay.setSelection(k.dayOfWeek - 1);
                    spWeekType.setSelection(k.weekType);
                    startMin = k.startMin;
                    endMin = k.endMin;
                    break;
                }
            }
        } else {
            etStartWeek.setText("1");
            etEndWeek.setText("16");
        }
        updateTimeButtons();

        btnStart.setOnClickListener(v -> pickTime(true));
        btnEnd.setOnClickListener(v -> pickTime(false));
        findViewById(R.id.btn_save).setOnClickListener(v -> save());
        findViewById(R.id.btn_cancel).setOnClickListener(v -> finish());
    }

    private void updateTimeButtons() {
        btnStart.setText("开始 " + Course.fmtMin(startMin));
        btnEnd.setText("结束 " + Course.fmtMin(endMin));
    }

    private void pickTime(boolean isStart) {
        int cur = isStart ? startMin : endMin;
        new TimePickerDialog(this, (view, h, m) -> {
            if (isStart) startMin = h * 60 + m;
            else endMin = h * 60 + m;
            updateTimeButtons();
        }, cur / 60, cur % 60, true).show();
    }

    private void save() {
        String name = etName.getText().toString().trim();
        if (name.isEmpty()) {
            Toast.makeText(this, "请填写课程名", Toast.LENGTH_SHORT).show();
            return;
        }
        int sw, ew;
        try {
            sw = Integer.parseInt(etStartWeek.getText().toString().trim());
            ew = Integer.parseInt(etEndWeek.getText().toString().trim());
        } catch (NumberFormatException e) {
            Toast.makeText(this, "请填写正确的周次数字", Toast.LENGTH_SHORT).show();
            return;
        }
        if (sw < 1 || ew < sw) {
            Toast.makeText(this, "周次范围不正确", Toast.LENGTH_SHORT).show();
            return;
        }
        if (endMin <= startMin) {
            Toast.makeText(this, "结束时间需晚于开始时间", Toast.LENGTH_SHORT).show();
            return;
        }
        Course k = new Course();
        k.id = id;
        k.name = name;
        k.location = etLocation.getText().toString().trim();
        k.dayOfWeek = spDay.getSelectedItemPosition() + 1;
        k.startMin = startMin;
        k.endMin = endMin;
        k.startWeek = sw;
        k.endWeek = ew;
        k.weekType = spWeekType.getSelectedItemPosition();
        if (id < 0) DbHelper.get(this).insert(k);
        else DbHelper.get(this).update(k);
        ReminderScheduler.rescheduleAll(this);
        Toast.makeText(this, "已保存,提醒已更新", Toast.LENGTH_SHORT).show();
        finish();
    }
}
