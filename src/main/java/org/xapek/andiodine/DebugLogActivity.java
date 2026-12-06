package org.xapek.andiodine;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.CompoundButton;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

public class DebugLogActivity extends Activity {
    private TextView mLogView;
    private ScrollView mScrollView;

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

        LinearLayout btnBar = new LinearLayout(this);
        btnBar.setOrientation(LinearLayout.HORIZONTAL);

        Button btnRefresh = new Button(this);
        btnRefresh.setText(R.string.debug_log_refresh);
        btnRefresh.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                refreshLog();
            }
        });

        Button btnCopy = new Button(this);
        btnCopy.setText(R.string.debug_log_copy);
        btnCopy.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                if (cm != null) {
                    cm.setPrimaryClip(ClipData.newPlainText("AndIodine Debug Log", mLogView.getText()));
                    Toast.makeText(DebugLogActivity.this, R.string.debug_log_copied, Toast.LENGTH_SHORT).show();
                }
            }
        });

        Button btnClear = new Button(this);
        btnClear.setText(R.string.debug_log_clear);
        btnClear.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                AppLogger.clear(DebugLogActivity.this);
                refreshLog();
            }
        });

        btnBar.addView(btnRefresh);
        btnBar.addView(btnCopy);
        btnBar.addView(btnClear);
        root.addView(btnBar);

        mScrollView = new ScrollView(this);
        mLogView = new TextView(this);
        mLogView.setTextSize(12);
        mLogView.setTextIsSelectable(true);
        mScrollView.addView(mLogView);
        root.addView(mScrollView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1.0f));

        setContentView(root);
        refreshLog();
    }

    private void refreshLog() {
        mLogView.setText(AppLogger.readAll(this));
        mScrollView.post(new Runnable() {
            @Override
            public void run() {
                mScrollView.fullScroll(View.FOCUS_DOWN);
            }
        });
    }
}
