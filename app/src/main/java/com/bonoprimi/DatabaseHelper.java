package com.bonoprimi;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.util.ArrayList;
import java.util.List;

public final class DatabaseHelper extends SQLiteOpenHelper {
    private static final String DATABASE_NAME = "bonoprimi.db";
    private static final int DATABASE_VERSION = 2;

    public DatabaseHelper(Context context) {
        super(context, DATABASE_NAME, null, DATABASE_VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE draws (" +
                "game TEXT NOT NULL, " +
                "draw_date TEXT NOT NULL, " +
                "numbers TEXT NOT NULL, " +
                "complementary INTEGER NOT NULL, " +
                "reintegro INTEGER NOT NULL, " +
                "PRIMARY KEY (game, draw_date))");
        db.execSQL("CREATE TABLE combinations (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "game TEXT NOT NULL, " +
                "created_at INTEGER NOT NULL, " +
                "numbers TEXT NOT NULL, " +
                "complementary INTEGER NOT NULL DEFAULT -1, " +
                "reintegro INTEGER NOT NULL)");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        if (oldVersion < 2) {
            db.execSQL("ALTER TABLE combinations ADD COLUMN complementary INTEGER NOT NULL DEFAULT -1");
        }
    }

    public void saveDraws(List<Draw> draws) {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            for (Draw draw : draws) {
                ContentValues values = new ContentValues();
                values.put("game", draw.game.name());
                values.put("draw_date", draw.date);
                values.put("numbers", encode(draw.numbers));
                values.put("complementary", draw.complementary);
                values.put("reintegro", draw.reintegro);
                db.insertWithOnConflict("draws", null, values, SQLiteDatabase.CONFLICT_REPLACE);
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    public List<Draw> getDraws(LotteryGame game, int limit) {
        return getDraws(game, null, null, limit);
    }

    public List<Draw> getDrawsSince(LotteryGame game, String firstDate) {
        return getDraws(game, firstDate, null, 0);
    }

    public List<Draw> getDrawsBetween(LotteryGame game, String firstDate, String lastDate) {
        return getDraws(game, firstDate, lastDate, 0);
    }

    private List<Draw> getDraws(
            LotteryGame game, String firstDate, String lastDate, int limit) {
        List<Draw> result = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        String selection = "game = ?";
        List<String> selectionArgs = new ArrayList<>();
        selectionArgs.add(game.name());
        if (firstDate != null) {
            selection += " AND draw_date >= ?";
            selectionArgs.add(firstDate);
        }
        if (lastDate != null) {
            selection += " AND draw_date <= ?";
            selectionArgs.add(lastDate);
        }
        String limitValue = limit > 0 ? Integer.toString(limit) : null;
        try (Cursor cursor = db.query(
                "draws",
                new String[]{"draw_date", "numbers", "complementary", "reintegro"},
                selection,
                selectionArgs.toArray(new String[0]),
                null,
                null,
                "draw_date DESC",
                limitValue)) {
            while (cursor.moveToNext()) {
                result.add(new Draw(
                        game,
                        cursor.getString(0),
                        decode(cursor.getString(1)),
                        cursor.getInt(2),
                        cursor.getInt(3)));
            }
        }
        return result;
    }

    public long saveCombination(
            LotteryGame game, int[] numbers, int complementary, int reintegro) {
        ContentValues values = new ContentValues();
        values.put("game", game.name());
        values.put("created_at", System.currentTimeMillis());
        values.put("numbers", encode(numbers));
        values.put("complementary", complementary);
        values.put("reintegro", reintegro);
        return getWritableDatabase().insertOrThrow("combinations", null, values);
    }

    public int deleteCombination(long id) {
        return getWritableDatabase().delete(
                "combinations", "id = ?", new String[]{Long.toString(id)});
    }

    public List<SavedCombination> getSavedCombinations(LotteryGame game, int limit) {
        List<SavedCombination> result = new ArrayList<>();
        String limitValue = limit > 0 ? Integer.toString(limit) : null;
        try (Cursor cursor = getReadableDatabase().query(
                "combinations",
                new String[]{"id", "game", "created_at", "numbers", "complementary", "reintegro"},
                "game = ?",
                new String[]{game.name()},
                null,
                null,
                "id DESC",
                limitValue)) {
            while (cursor.moveToNext()) {
                result.add(new SavedCombination(
                        cursor.getLong(0),
                        LotteryGame.valueOf(cursor.getString(1)),
                        cursor.getLong(2),
                        decode(cursor.getString(3)),
                        cursor.getInt(4),
                        cursor.getInt(5)));
            }
        }
        return result;
    }

    private static String encode(int[] numbers) {
        StringBuilder builder = new StringBuilder();
        for (int i = 0; i < numbers.length; i++) {
            if (i > 0) {
                builder.append(',');
            }
            builder.append(numbers[i]);
        }
        return builder.toString();
    }

    private static int[] decode(String value) {
        String[] parts = value.split(",");
        int[] numbers = new int[parts.length];
        for (int i = 0; i < parts.length; i++) {
            numbers[i] = Integer.parseInt(parts[i]);
        }
        return numbers;
    }
}
