package org.xapek.andiodine;

import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.net.Uri;
import android.content.ContentValues;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Set;

public class SettingsBackupManager {
    public static void exportToUri(Context ctx, Uri uri) throws Exception {
        JSONObject root = new JSONObject();

        SharedPreferences prefs = ctx.getSharedPreferences(AppListActivity.PREFS_NAME, Context.MODE_PRIVATE);
        root.put("split_tunnel_enabled", prefs.getBoolean(AppListActivity.KEY_ENABLED, false));
        root.put("split_tunnel_mode", prefs.getString(AppListActivity.KEY_MODE, "whitelist"));
        root.put("debug_log_enabled", prefs.getBoolean(AppLogger.KEY_DEBUG_ENABLED, false));

        JSONArray pkgs = new JSONArray();
        Set<String> set = prefs.getStringSet(AppListActivity.KEY_PACKAGES, new HashSet<String>());
        for (String p : set) {
            pkgs.put(p);
        }
        root.put("split_packages", pkgs);

        // Export all SQLite tables from application databases dynamically
        JSONObject dbsJson = new JSONObject();
        String[] dbNames = ctx.databaseList();
        if (dbNames != null) {
            for (String dbName : dbNames) {
                if (dbName.endsWith("-journal") || dbName.endsWith("-wal") || dbName.endsWith("-shm")) continue;
                File dbFile = ctx.getDatabasePath(dbName);
                if (!dbFile.exists()) continue;
                SQLiteDatabase db = SQLiteDatabase.openDatabase(dbFile.getPath(), null, SQLiteDatabase.OPEN_READONLY);
                JSONObject tablesJson = new JSONObject();
                Cursor cTables = db.rawQuery("SELECT name FROM sqlite_master WHERE type='table' AND name NOT LIKE 'android_%' AND name NOT LIKE 'sqlite_%'", null);
                while (cTables.moveToNext()) {
                    String tableName = cTables.getString(0);
                    JSONArray rowsArr = new JSONArray();
                    Cursor cRows = db.rawQuery("SELECT * FROM " + tableName, null);
                    String[] cols = cRows.getColumnNames();
                    while (cRows.moveToNext()) {
                        JSONObject rowObj = new JSONObject();
                        for (int i = 0; i < cols.length; i++) {
                            if ("_id".equals(cols[i]) || "id".equals(cols[i])) continue;
                            int type = cRows.getType(i);
                            if (type == Cursor.FIELD_TYPE_INTEGER) {
                                rowObj.put(cols[i], cRows.getLong(i));
                            } else if (type == Cursor.FIELD_TYPE_FLOAT) {
                                rowObj.put(cols[i], cRows.getDouble(i));
                            } else if (type == Cursor.FIELD_TYPE_STRING) {
                                rowObj.put(cols[i], cRows.getString(i));
                            }
                        }
                        rowsArr.put(rowObj);
                    }
                    cRows.close();
                    tablesJson.put(tableName, rowsArr);
                }
                cTables.close();
                db.close();
                dbsJson.put(dbName, tablesJson);
            }
        }
        root.put("databases", dbsJson);

        OutputStream os = ctx.getContentResolver().openOutputStream(uri);
        if (os == null) throw new Exception("Cannot open output stream");
        os.write(root.toString(2).getBytes(StandardCharsets.UTF_8));
        os.close();
        AppLogger.log(ctx, "Настройки выгружены в JSON-файл");
    }

    public static void importFromUri(Context ctx, Uri uri) throws Exception {
        InputStream is = ctx.getContentResolver().openInputStream(uri);
        if (is == null) throw new Exception("Cannot open input stream");
        BufferedReader br = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8));
        StringBuilder sb = new StringBuilder();
        String line;
        while ((line = br.readLine()) != null) {
            sb.append(line);
        }
        br.close();

        JSONObject root = new JSONObject(sb.toString());
        SharedPreferences.Editor ed = ctx.getSharedPreferences(AppListActivity.PREFS_NAME, Context.MODE_PRIVATE).edit();
        if (root.has("split_tunnel_enabled")) {
            ed.putBoolean(AppListActivity.KEY_ENABLED, root.getBoolean("split_tunnel_enabled"));
        }
        if (root.has("split_tunnel_mode")) {
            ed.putString(AppListActivity.KEY_MODE, root.getString("split_tunnel_mode"));
        }
        if (root.has("debug_log_enabled")) {
            ed.putBoolean(AppLogger.KEY_DEBUG_ENABLED, root.getBoolean("debug_log_enabled"));
        }
        if (root.has("split_packages")) {
            JSONArray pkgs = root.getJSONArray("split_packages");
            Set<String> set = new HashSet<String>();
            for (int i = 0; i < pkgs.length(); i++) {
                set.add(pkgs.getString(i));
            }
            ed.putStringSet(AppListActivity.KEY_PACKAGES, set);
        }
        ed.apply();

        if (root.has("databases")) {
            JSONObject dbsJson = root.getJSONObject("databases");
            JSONArray dbNames = dbsJson.names();
            if (dbNames != null) {
                for (int d = 0; d < dbNames.length(); d++) {
                    String dbName = dbNames.getString(d);
                    File dbFile = ctx.getDatabasePath(dbName);
                    if (!dbFile.exists()) continue;
                    SQLiteDatabase db = SQLiteDatabase.openDatabase(dbFile.getPath(), null, SQLiteDatabase.OPEN_READWRITE);
                    JSONObject tablesJson = dbsJson.getJSONObject(dbName);
                    JSONArray tableNames = tablesJson.names();
                    if (tableNames != null) {
                        for (int t = 0; t < tableNames.length(); t++) {
                            String tableName = tableNames.getString(t);
                            JSONArray rowsArr = tablesJson.getJSONArray(tableName);
                            for (int r = 0; r < rowsArr.length(); r++) {
                                JSONObject rowObj = rowsArr.getJSONObject(r);
                                ContentValues cv = new ContentValues();
                                JSONArray colNames = rowObj.names();
                                if (colNames != null) {
                                    for (int c = 0; c < colNames.length(); c++) {
                                        String col = colNames.getString(c);
                                        Object val = rowObj.get(col);
                                        if (val instanceof Integer || val instanceof Long) {
                                            cv.put(col, ((Number) val).longValue());
                                        } else if (val instanceof Double || val instanceof Float) {
                                            cv.put(col, ((Number) val).doubleValue());
                                        } else if (val instanceof String) {
                                            cv.put(col, (String) val);
                                        }
                                    }
                                }
                                if (cv.size() > 0) {
                                    db.insert(tableName, null, cv);
                                }
                            }
                        }
                    }
                    db.close();
                }
            }
        }
        AppLogger.log(ctx, "Настройки успешно загружены из JSON-файла");
    }
}
