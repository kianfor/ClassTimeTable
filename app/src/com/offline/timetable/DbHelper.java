package com.offline.timetable;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.util.ArrayList;
import java.util.List;

/** 本地 SQLite 存储,所有数据只保存在手机上。 */
public class DbHelper extends SQLiteOpenHelper {
    private static DbHelper instance;

    public static synchronized DbHelper get(Context c) {
        if (instance == null) instance = new DbHelper(c.getApplicationContext());
        return instance;
    }

    private DbHelper(Context c) {
        super(c, "timetable.db", null, 1);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE course(" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT," +
                "name TEXT NOT NULL," +
                "location TEXT NOT NULL DEFAULT ''," +
                "day INTEGER NOT NULL," +
                "start_min INTEGER NOT NULL," +
                "end_min INTEGER NOT NULL," +
                "start_week INTEGER NOT NULL," +
                "end_week INTEGER NOT NULL," +
                "week_type INTEGER NOT NULL DEFAULT 0)");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldV, int newV) { }

    private static Course read(Cursor c) {
        Course k = new Course();
        k.id = c.getLong(0);
        k.name = c.getString(1);
        k.location = c.getString(2);
        k.dayOfWeek = c.getInt(3);
        k.startMin = c.getInt(4);
        k.endMin = c.getInt(5);
        k.startWeek = c.getInt(6);
        k.endWeek = c.getInt(7);
        k.weekType = c.getInt(8);
        return k;
    }

    private static ContentValues vals(Course k) {
        ContentValues v = new ContentValues();
        v.put("name", k.name);
        v.put("location", k.location);
        v.put("day", k.dayOfWeek);
        v.put("start_min", k.startMin);
        v.put("end_min", k.endMin);
        v.put("start_week", k.startWeek);
        v.put("end_week", k.endWeek);
        v.put("week_type", k.weekType);
        return v;
    }

    public long insert(Course k) {
        return getWritableDatabase().insert("course", null, vals(k));
    }

    public int update(Course k) {
        return getWritableDatabase().update("course", vals(k), "id=?", new String[]{String.valueOf(k.id)});
    }

    public void delete(long id) {
        getWritableDatabase().delete("course", "id=?", new String[]{String.valueOf(id)});
    }

    public void deleteAll() {
        getWritableDatabase().delete("course", null, null);
    }

    public List<Course> all() {
        List<Course> out = new ArrayList<>();
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT id,name,location,day,start_min,end_min,start_week,end_week,week_type FROM course ORDER BY day,start_min", null);
        while (c.moveToNext()) out.add(read(c));
        c.close();
        return out;
    }
}
