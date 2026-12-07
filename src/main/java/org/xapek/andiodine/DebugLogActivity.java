package org.xapek.andiodine;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.DialogInterface;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Locale;

public class DebugLogActivity extends Activity {
    private TextView tvLog;
    private ScrollView scrollView;
    private Button btnPing;
    private Button btnSpeed;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (12 * getResources().getDisplayMetrics().density);
        root.setPadding(pad, pad, pad, pad);

        CheckBox cbEnable = new CheckBox(this);
        cbEnable.setText(R.string.debug_log_enable);
        cbEnable.setChecked(AppLogger.isEnabled(this));
        cbEnable.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                AppLogger.setEnabled(DebugLogActivity.this, isChecked);
                refreshLog();
            }
        });
        root.addView(cbEnable);

        // Первый ряд кнопок: Обновить, Копировать, Очистить
        LinearLayout btnRow1 = new LinearLayout(this);
        btnRow1.setOrientation(LinearLayout.HORIZONTAL);
        btnRow1.setPadding(0, pad / 2, 0, pad / 4);

        Button btnRefresh = new Button(this);
        btnRefresh.setText(R.string.debug_log_refresh);
        btnRefresh.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                AppLogger.dumpNativeLogcat(DebugLogActivity.this);
                refreshLog();
            }
        });
        btnRow1.addView(btnRefresh);

        Button btnCopy = new Button(this);
        btnCopy.setText(R.string.debug_log_copy);
        btnCopy.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                if (cm != null) {
                    cm.setPrimaryClip(ClipData.newPlainText("AndIodine Log", tvLog.getText().toString()));
                    Toast.makeText(DebugLogActivity.this, R.string.debug_log_copied, Toast.LENGTH_SHORT).show();
                }
            }
        });
        btnRow1.addView(btnCopy);

        Button btnClear = new Button(this);
        btnClear.setText(R.string.debug_log_clear);
        btnClear.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                AppLogger.clearLog(DebugLogActivity.this);
                refreshLog();
                Toast.makeText(DebugLogActivity.this, R.string.debug_log_cleared, Toast.LENGTH_SHORT).show();
            }
        });
        btnRow1.addView(btnClear);
        root.addView(btnRow1);

        // Второй ряд кнопок: Пинг и Замер скорости
        LinearLayout btnRow2 = new LinearLayout(this);
        btnRow2.setOrientation(LinearLayout.HORIZONTAL);
        btnRow2.setPadding(0, 0, 0, pad / 2);

        btnPing = new Button(this);
        btnPing.setText(R.string.debug_btn_ping);
        btnPing.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showTargetDialog(getString(R.string.debug_btn_ping), "ya.ru", true);
            }
        });
        btnRow2.addView(btnPing);

        btnSpeed = new Button(this);
        btnSpeed.setText(R.string.debug_btn_speed);
        btnSpeed.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showTargetDialog(getString(R.string.debug_btn_speed), "http://10.0.0", false);
            }
        });
        btnRow2.addView(btnSpeed);
        root.addView(btnRow2);

        scrollView = new ScrollView(this);
        tvLog = new TextView(this);
        tvLog.setTypeface(Typeface.MONOSPACE);
        tvLog.setTextSize(12f);
        tvLog.setTextIsSelectable(true);
        scrollView.addView(tvLog);

        root.addView(scrollView, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.MATCH_PARENT));

        setContentView(root);
        refreshLog();
    }

    private void showTargetDialog(String title, String defaultTarget, final boolean isPing) {
        final EditText input = new EditText(this);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        input.setText(defaultTarget);
        input.setSelection(defaultTarget.length());

        int pad = (int) (16 * getResources().getDisplayMetrics().density);
        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setPadding(pad, pad / 2, pad, 0);
        container.addView(input);

        new AlertDialog.Builder(this)
                .setTitle(title)
                .setView(container)
                .setPositiveButton("OK", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        String target = input.getText() != null ? input.getText().toString().trim() : "";
                        if (target.isEmpty()) return;
                        if (isPing) {
                            runPingTest(target);
                        } else {
                            if (!target.startsWith("http://") && !target.startsWith("https://")) {
                                target = "https://" + target;
                            }
                            runSpeedTest(target);
                        }
                    }
                })
                .setNegativeButton(R.string.pref_description_cancel, null)
                .show();
    }

    private void refreshLog() {
        String text = AppLogger.readLog(this);
        if (text.isEmpty()) {
            tvLog.setText(R.string.debug_log_empty);
        } else {
            tvLog.setText(text);
        }
        scrollView.post(new Runnable() {
            @Override
            public void run() {
                scrollView.fullScroll(View.FOCUS_DOWN);
            }
        });
    }

    private void runPingTest(final String host) {
        btnPing.setEnabled(false);
        AppLogger.logForce(this, ">>> Запуск теста ПИНГ (" + host + ")...");
        refreshLog();

        new Thread(new Runnable() {
            @Override
            public void run() {
                execPing(host, 4);
                AppLogger.logForce(DebugLogActivity.this, ">>> Тест ПИНГ завершён.");
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        btnPing.setEnabled(true);
                        refreshLog();
                    }
                });
            }
        }).start();
    }

    private void execPing(String host, int count) {
        try {
            java.lang.Process p = Runtime.getRuntime().exec(new String[]{"/system/bin/ping", "-c", String.valueOf(count), "-W", "4", host});
            BufferedReader br = new BufferedReader(new InputStreamReader(p.getInputStream()));
            String line;
            boolean gotOutput = false;
            while ((line = br.readLine()) != null) {
                if (line.contains("bytes from") || line.contains("packets transmitted") || line.contains("rtt min")) {
                    AppLogger.logForce(this, "  " + line.trim());
                    gotOutput = true;
                }
            }
            br.close();
            p.waitFor();
            if (!gotOutput) {
                AppLogger.logForce(this, "  Нет ответа от " + host + " (таймаут или узел недоступен)");
            }
        } catch (Exception e) {
            AppLogger.logForce(this, "  Ошибка пинга " + host + ": " + e.getMessage());
        }
    }

    private void runSpeedTest(final String targetUrl) {
        btnSpeed.setEnabled(false);
        AppLogger.logForce(this, ">>> Запуск замера СКОРОСТИ (" + targetUrl + ", до 64 КБ)...");
        refreshLog();

        new Thread(new Runnable() {
            @Override
            public void run() {
                measureUrl(targetUrl, 65536);
                AppLogger.logForce(DebugLogActivity.this, ">>> Замер СКОРОСТИ завершён.");
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        btnSpeed.setEnabled(true);
                        refreshLog();
                    }
                });
            }
        }).start();
    }

    private void measureUrl(String urlStr, int maxBytes) {
        HttpURLConnection conn = null;
        try {
            long tStart = System.currentTimeMillis();
            URL url = new URL(urlStr);
            conn = (HttpURLConnection) url.openConnection();
            conn.setConnectTimeout(10000);
            conn.setReadTimeout(15000);
            conn.setUseCaches(false);
            int code = conn.getResponseCode();
            long tConnect = System.currentTimeMillis() - tStart;
InputStream is = conn.getInputStream();
byte[] buf = new byte[2048];
int totalBytes = 0;
int n;
long tDataStart = System.currentTimeMillis();
while ((n = is.read(buf)) != -1) {
totalBytes += n;
if (totalBytes >= maxBytes) break;
}
is.close();
long elapsedMs = System.currentTimeMillis() - tDataStart;
if (elapsedMs <= 0) elapsedMs = 1;
double kbPerSec = (totalBytes / 1024.0) / (elapsedMs / 1000.0);
double kbps = (totalBytes * 8.0 / 1000.0) / (elapsedMs / 1000.0);
AppLogger.logForce(this, String.format(Locale.US,
"  HTTP %d | Отклик: %d мс | Скачано: %.1f КБ за %.2f с | Скорость: %.2f КБ/с (%.1f Кбит/с)",
code, tConnect, totalBytes / 1024.0, elapsedMs / 1000.0, kbPerSec, kbps));
} catch (Exception e) {
AppLogger.logForce(this, "  Ошибка замера (" + urlStr + "): " + e.getMessage());
} finally {
if (conn != null) conn.disconnect();
}
}
}
