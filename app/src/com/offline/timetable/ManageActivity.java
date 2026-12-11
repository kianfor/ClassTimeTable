package com.offline.timetable;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

/** 课表管理:全部课程列表,点击编辑,长按删除,支持导入与清空。 */
public class ManageActivity extends Activity {
    private static final int REQ_IMPORT = 201;

    private final List<Course> courses = new ArrayList<>();
    private final CourseAdapter adapter = new CourseAdapter();
    private TextView emptyView;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_manage);
        setTitle("课表管理");
        ListView list = findViewById(R.id.course_list);
        emptyView = findViewById(R.id.empty_view);
        list.setAdapter(adapter);
        list.setEmptyView(emptyView);

        list.setOnItemClickListener((parent, view, position, id) -> {
            Intent i = new Intent(this, EditCourseActivity.class);
            i.putExtra("id", courses.get(position).id);
            startActivity(i);
        });
        list.setOnItemLongClickListener((parent, view, position, id) -> {
            Course k = courses.get(position);
            new AlertDialog.Builder(this)
                    .setTitle("删除课程")
                    .setMessage("确定删除「" + k.name + "」(" + k.dayText() + " " + k.timeText() + ")?")
                    .setPositiveButton("删除", (d, w) -> {
                        DbHelper.get(this).delete(k.id);
                        ReminderScheduler.rescheduleAll(this);
                        refresh();
                    })
                    .setNegativeButton("取消", null)
                    .show();
            return true;
        });

        findViewById(R.id.btn_add).setOnClickListener(v ->
                startActivity(new Intent(this, EditCourseActivity.class)));
        findViewById(R.id.btn_import).setOnClickListener(v ->
                CsvImporter.startImport(this, REQ_IMPORT));
        findViewById(R.id.btn_clear).setOnClickListener(v ->
                new AlertDialog.Builder(this)
                        .setTitle("清空课表")
                        .setMessage("将删除全部课程与对应提醒,确定?")
                        .setPositiveButton("清空", (d, w) -> {
                            DbHelper.get(this).deleteAll();
                            ReminderScheduler.rescheduleAll(this);
                            refresh();
                        })
                        .setNegativeButton("取消", null)
                        .show());
    }

    @Override
    protected void onResume() {
        super.onResume();
        refresh();
        ReminderScheduler.rescheduleAll(this);
    }

    private void refresh() {
        courses.clear();
        courses.addAll(DbHelper.get(this).all());
        adapter.notifyDataSetChanged();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_IMPORT && resultCode == RESULT_OK && data != null && data.getData() != null) {
            Uri uri = data.getData();
            CsvImporter.handleImportResult(this, uri);
            refresh();
        }
    }

    private class CourseAdapter extends BaseAdapter {
        @Override public int getCount() { return courses.size(); }
        @Override public Object getItem(int p) { return courses.get(p); }
        @Override public long getItemId(int p) { return courses.get(p).id; }

        @Override
        public View getView(int p, View convertView, ViewGroup parent) {
            View v = convertView != null ? convertView
                    : getLayoutInflater().inflate(R.layout.item_course, parent, false);
            Course k = courses.get(p);
            ((TextView) v.findViewById(R.id.item_name)).setText(k.name);
            String loc = k.location.isEmpty() ? "" : " · " + k.location;
            ((TextView) v.findViewById(R.id.item_detail)).setText(
                    k.dayText() + " " + k.timeText() + loc + "\n" + k.weekText());
            return v;
        }
    }
}
