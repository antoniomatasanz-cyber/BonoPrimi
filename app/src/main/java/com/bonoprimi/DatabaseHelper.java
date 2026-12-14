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
    private static final int DATABASE_VERSION = 3;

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
        createHistorySourceTable(db);
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        if (oldVersion < 2) {
            db.execSQL("ALTER TABLE combinations ADD COLUMN complementary INTEGER NOT NULL DEFAULT -1");
        }
        if (oldVersion < 3) {
            createHistorySourceTable(db);
        }
    }

    public void saveDraws(List<Draw> draws) {
        persistDraws(draws, SQLiteDatabase.CONFLICT_REPLACE);
    }

    public void saveRecentDraws(List<Draw> draws) {
        // A recent result is an authoritative correction for the same draw date.
        // IGNORE left stale or incomplete rows in the local history indefinitely.
        persistDraws(draws, SQLiteDatabase.CONFLICT_REPLACE);
    }

    private void persistDraws(List<Draw> draws, int conflictAlgorithm) {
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
                db.insertWithOnConflict("draws", null, values, conflictAlgorithm);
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

    public void saveHistorySourceInfo(LotteryGame game, HistorySourceInfo info) {
        ContentValues values = new ContentValues();
        values.put("game", game.name());
        values.put("source", info.source);
        values.put("recent_draw_count", info.recentDrawCount);
        if (info.recentStatistics == null) {
            values.put("statistics_draw_count", 0);
            values.put("number_frequencies", "");
        } else {
            values.put("statistics_draw_count", info.recentStatistics.drawCount);
            values.put("number_frequencies", encode(info.recentStatistics.numberFrequencies));
        }
        getWritableDatabase().insertWithOnConflict(
                "history_source_info", null, values, SQLiteDatabase.CONFLICT_REPLACE);
    }

    public HistorySourceInfo getHistorySourceInfo(LotteryGame game) {
        try (Cursor cursor = getReadableDatabase().query(
                "history_source_info",
                new String[]{"source", "recent_draw_count",
                        "statistics_draw_count", "number_frequencies"},
                "game = ?",
                new String[]{game.name()},
                null,
                null,
                null,
                "1")) {
            if (!cursor.moveToFirst()) {
                return null;
            }
            int statisticsDrawCount = cursor.getInt(2);
            RecentLotteryStatistics statistics = statisticsDrawCount > 0
                    ? new RecentLotteryStatistics(
                            statisticsDrawCount, decode(cursor.getString(3)))
                    : null;
            return new HistorySourceInfo(
                    cursor.getString(0), cursor.getInt(1), statistics);
        }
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

    private static void createHistorySourceTable(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE history_source_info (" +
                "game TEXT PRIMARY KEY, " +
                "source TEXT NOT NULL, " +
                "recent_draw_count INTEGER NOT NULL, " +
                "statistics_draw_count INTEGER NOT NULL, " +
                "number_frequencies TEXT NOT NULL)");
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
