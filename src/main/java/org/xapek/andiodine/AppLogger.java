package org.xapek.andiodine;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Process;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class AppLogger {
    private static final String PREFS_NAME = "andiodine_prefs";
    public static final String KEY_DEBUG_ENABLED = "debug_log_enabled";
    private static final String LOG_FILE_NAME = "andiodine_debug.log";
    private static final long MAX_LOG_SIZE = 256 * 1024; // 256 KB

    public static boolean isEnabled(Context context) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        return prefs.getBoolean(KEY_DEBUG_ENABLED, false);
    }

    public static void setEnabled(Context context, boolean enabled) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        prefs.edit().putBoolean(KEY_DEBUG_ENABLED, enabled).apply();
        if (enabled) {
            logForce(context, "=== Подробное диагностическое логирование включено ===");
        }
    }

    public static void log(Context context, String message) {
        if (!isEnabled(context)) return;
        logForce(context, message);
    }

    public static void logNative(Context context, String nativeMsg) {
        if (!isEnabled(context) || nativeMsg == null) return;
        String clean = nativeMsg.trim();
        if (clean.isEmpty() || ".".equals(clean)) return;
        logForce(context, "[libiodine] " + clean);
    }

    public static synchronized void logForce(Context context, String message) {
        try {
            File file = new File(context.getFilesDir(), LOG_FILE_NAME);
            if (file.exists() && file.length() > MAX_LOG_SIZE) {
                file.delete();
            }
            String time = new SimpleDateFormat("HH:mm:ss.SSS", Locale.getDefault()).format(new Date());
            String line = "[" + time + "] " + message + "\n";
            FileOutputStream fos = new FileOutputStream(file, true);
            fos.write(line.getBytes("UTF-8"));
            fos.close();
        } catch (Exception ignored) {
        }
    }

    public static synchronized String readLog(Context context) {
        try {
            File file = new File(context.getFilesDir(), LOG_FILE_NAME);
            if (!file.exists()) return "";
            FileInputStream fis = new FileInputStream(file);
            byte[] data = new byte[(int) file.length()];
            int read = fis.read(data);
            fis.close();
            if (read <= 0) return "";
            return new String(data, 0, read, "UTF-8");
        } catch (Exception e) {
            return "Ошибка чтения лога: " + e.getMessage();
        }
    }

    public static synchronized void clearLog(Context context) {
        try {
            File file = new File(context.getFilesDir(), LOG_FILE_NAME);
            if (file.exists()) {
                file.delete();
            }
        } catch (Exception ignored) {
        }
    }

    public static void dumpNativeLogcat(Context context) {
        if (!isEnabled(context)) return;
        try {
            int pid = Process.myPid();
            java.lang.Process p = Runtime.getRuntime().exec(new String[]{"logcat", "-d", "-v", "time", "--pid=" + pid});
            BufferedReader br = new BufferedReader(new InputStreamReader(p.getInputStream()));
            String line;
            StringBuilder sb = new StringBuilder();
            int count = 0;
            while ((line = br.readLine()) != null) {
                if ((line.contains("iodine") || line.contains("Iodine") || line.contains("NATIVE"))
                        && !line.contains("InsetsSourceConsumer")
                        && !line.contains("MSHandlerLifeCycle")
                        && !line.contains("ActivityThread")
                        && !line.contains("LoadedApk")
                        && !line.contains("secipm")) {
                    sb.append("  ").append(line).append("\n");
                    count++;
                }
            }
            br.close();
            if (count > 0) {
                logForce(context, "[logcat C-движка (" + count + " строк)]:\n" + sb.toString().trim());
            }
        } catch (Exception e) {
            logForce(context, "[logcat] Не удалось прочитать системный буфер: " + e.getMessage());
        }
    }
}
