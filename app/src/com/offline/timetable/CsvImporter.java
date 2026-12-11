package com.offline.timetable;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * CSV 课表导入。列顺序:
 * 课程名,星期,开始时间,结束时间,开始周,结束周,单双周,地点
 * 星期支持 1-7 / 周一..周日 / 星期一..星期天;单双周支持 全/单/双(可留空=全)。
 */
public class CsvImporter {
    public static class Result {
        public int imported;
        public List<String> errors = new ArrayList<>();
    }

    public static void startImport(Activity a, int requestCode) {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        a.startActivityForResult(i, requestCode);
    }

    /** 处理文件选择结果,弹出导入报告。 */
    public static void handleImportResult(Activity a, Uri uri) {
        try {
            InputStream in = a.getContentResolver().openInputStream(uri);
            Result r = importCsv(a, in);
            StringBuilder msg = new StringBuilder("成功导入 " + r.imported + " 门课程。");
            if (!r.errors.isEmpty()) {
                msg.append("\n\n以下行未导入:\n");
                for (String e : r.errors) msg.append(e).append("\n");
            }
            new AlertDialog.Builder(a)
                    .setTitle("导入结果")
                    .setMessage(msg.toString())
                    .setPositiveButton("确定", null)
                    .show();
        } catch (Exception e) {
            new AlertDialog.Builder(a)
                    .setTitle("导入失败")
                    .setMessage(String.valueOf(e.getMessage()))
                    .setPositiveButton("确定", null)
                    .show();
        }
    }

    public static Result importCsv(Context c, InputStream in) throws Exception {
        Result r = new Result();
        BufferedReader br = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
        DbHelper db = DbHelper.get(c);
        String line;
        int lineNo = 0;
        while ((line = br.readLine()) != null) {
            lineNo++;
            if (lineNo == 1 && line.startsWith("\uFEFF")) line = line.substring(1);
            line = line.trim().replace('，', ',');
            if (line.isEmpty()) continue;
            String[] f = line.split(",", -1);
            for (int i = 0; i < f.length; i++) f[i] = f[i].trim();
            if (f[0].equals("课程名") || f[0].equalsIgnoreCase("name")) continue;
            try {
                if (f.length < 6) throw new IllegalArgumentException("至少需要6列:课程名,星期,开始时间,结束时间,开始周,结束周");
                Course k = new Course();
                k.name = f[0];
                if (k.name.isEmpty()) throw new IllegalArgumentException("课程名为空");
                k.dayOfWeek = parseDay(f[1]);
                k.startMin = Course.parseTime(f[2]);
                k.endMin = Course.parseTime(f[3]);
                if (k.endMin <= k.startMin) throw new IllegalArgumentException("结束时间需晚于开始时间");
                k.startWeek = Integer.parseInt(f[4]);
                k.endWeek = Integer.parseInt(f[5]);
                if (k.startWeek < 1 || k.endWeek < k.startWeek) throw new IllegalArgumentException("周次范围错误");
                k.weekType = f.length > 6 ? parseWeekType(f[6]) : 0;
                k.location = f.length > 7 ? f[7] : "";
                db.insert(k);
                r.imported++;
            } catch (Exception e) {
                r.errors.add("第" + lineNo + "行: " + e.getMessage());
            }
        }
        br.close();
        ReminderScheduler.rescheduleAll(c);
        return r;
    }

    static int parseDay(String s) {
        s = s.trim();
        if (s.matches("[1-7]")) return Integer.parseInt(s);
        String[] names = {"一", "二", "三", "四", "五", "六", "日"};
        for (int i = 0; i < 7; i++) {
            if (s.equals("周" + names[i]) || s.equals("星期" + names[i])) return i + 1;
        }
        if (s.equals("星期天") || s.equals("周天")) return 7;
        throw new IllegalArgumentException("星期格式错误: " + s);
    }

    static int parseWeekType(String s) {
        if (s.isEmpty() || s.equals("全") || s.equals("每周") || s.equalsIgnoreCase("all")) return 0;
        if (s.equals("单") || s.equals("单周") || s.equalsIgnoreCase("odd")) return 1;
        if (s.equals("双") || s.equals("双周") || s.equalsIgnoreCase("even")) return 2;
        throw new IllegalArgumentException("单双周格式错误: " + s);
    }
}
