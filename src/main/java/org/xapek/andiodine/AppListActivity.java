package org.xapek.andiodine;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class AppListActivity extends Activity {
    public static final String PREFS_NAME = "SplitTunnelPrefs";
    public static final String KEY_ENABLED = "split_tunnel_enabled";
    public static final String KEY_MODE = "split_tunnel_mode"; // "whitelist" or "blacklist"
    public static final String KEY_PACKAGES = "allowed_packages";

    private SharedPreferences prefs;
    private Set<String> selectedPackages;
    private List<AppItem> allApps = new ArrayList<AppItem>();
    private List<AppItem> filteredApps = new ArrayList<AppItem>();
    private AppAdapter adapter;

    private static class AppItem {
        String label;
        String packageName;
        Drawable icon;
        boolean selected;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        selectedPackages = new HashSet<String>(prefs.getStringSet(KEY_PACKAGES, new HashSet<String>()));
        boolean enabled = prefs.getBoolean(KEY_ENABLED, false);
        String currentMode = prefs.getString(KEY_MODE, "whitelist");

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (12 * getResources().getDisplayMetrics().density);
        root.setPadding(pad, pad, pad, pad);

        final CheckBox enableCheck = new CheckBox(this);
        enableCheck.setText(R.string.split_tunnel_enable);
        enableCheck.setChecked(enabled);
        enableCheck.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                prefs.edit().putBoolean(KEY_ENABLED, enableCheck.isChecked()).apply();
                AppLogger.log(AppListActivity.this, "Split Tunneling enabled=" + enableCheck.isChecked());
            }
        });
        root.addView(enableCheck);

        RadioGroup modeGroup = new RadioGroup(this);
        modeGroup.setOrientation(RadioGroup.VERTICAL);

        final RadioButton rbWhitelist = new RadioButton(this);
        rbWhitelist.setId(2001);
        rbWhitelist.setText(R.string.split_mode_whitelist);

        final RadioButton rbBlacklist = new RadioButton(this);
        rbBlacklist.setId(2002);
        rbBlacklist.setText(R.string.split_mode_blacklist);

        modeGroup.addView(rbWhitelist);
        modeGroup.addView(rbBlacklist);

        if ("blacklist".equals(currentMode)) {
            rbBlacklist.setChecked(true);
        } else {
            rbWhitelist.setChecked(true);
        }

        modeGroup.setOnCheckedChangeListener(new RadioGroup.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(RadioGroup group, int checkedId) {
                String mode = (checkedId == 2002) ? "blacklist" : "whitelist";
                prefs.edit().putString(KEY_MODE, mode).apply();
                AppLogger.log(AppListActivity.this, "Split Tunneling mode=" + mode);
            }
        });
        root.addView(modeGroup);

        EditText searchBox = new EditText(this);
        searchBox.setHint(R.string.split_tunnel_search);
        searchBox.setSingleLine(true);
        root.addView(searchBox);

        ListView listView = new ListView(this);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1.0f);
        listView.setLayoutParams(lp);
        root.addView(listView);

        setContentView(root);

        loadApps();
        adapter = new AppAdapter();
        listView.setAdapter(adapter);

        searchBox.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                filterApps(s.toString());
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });
    }

    private void loadApps() {
        PackageManager pm = getPackageManager();
        List<ApplicationInfo> packages = pm.getInstalledApplications(PackageManager.GET_META_DATA);
        String myPkg = getPackageName();

        for (ApplicationInfo appInfo : packages) {
            if (appInfo.packageName.equals(myPkg)) continue;
            if (pm.getLaunchIntentForPackage(appInfo.packageName) == null) continue;

            AppItem item = new AppItem();
            item.label = appInfo.loadLabel(pm).toString();
            item.packageName = appInfo.packageName;
            item.icon = appInfo.loadIcon(pm);
            item.selected = selectedPackages.contains(item.packageName);
            allApps.add(item);
        }

        Collections.sort(allApps, new Comparator<AppItem>() {
            @Override
            public int compare(AppItem a, AppItem b) {
                if (a.selected != b.selected) {
                    return a.selected ? -1 : 1;
                }
                return a.label.compareToIgnoreCase(b.label);
            }
        });

        filteredApps.addAll(allApps);
    }

    private void filterApps(String query) {
        filteredApps.clear();
        String q = query.toLowerCase().trim();
        for (AppItem item : allApps) {
            if (q.isEmpty() || item.label.toLowerCase().contains(q) || item.packageName.toLowerCase().contains(q)) {
                filteredApps.add(item);
            }
        }
        adapter.notifyDataSetChanged();
    }

    private void saveSelection() {
        prefs.edit().putStringSet(KEY_PACKAGES, new HashSet<String>(selectedPackages)).apply();
    }

    private class AppAdapter extends BaseAdapter {
        @Override
        public int getCount() {
            return filteredApps.size();
        }

        @Override
        public Object getItem(int position) {
            return filteredApps.get(position);
        }

        @Override
        public long getItemId(int position) {
            return position;
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            LinearLayout row;
            ImageView iconView;
            TextView titleView;
            TextView pkgView;
            CheckBox checkBox;

            if (convertView == null) {
                row = new LinearLayout(AppListActivity.this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                int p = (int) (8 * getResources().getDisplayMetrics().density);
                row.setPadding(p, p, p, p);

                iconView = new ImageView(AppListActivity.this);
                int iconSize = (int) (40 * getResources().getDisplayMetrics().density);
                LinearLayout.LayoutParams iconLp = new LinearLayout.LayoutParams(iconSize, iconSize);
                iconLp.rightMargin = p;
                iconView.setLayoutParams(iconLp);
                iconView.setId(1001);
                row.addView(iconView);

                LinearLayout textCol = new LinearLayout(AppListActivity.this);
                textCol.setOrientation(LinearLayout.VERTICAL);
                LinearLayout.LayoutParams textLp = new LinearLayout.LayoutParams(
                        0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f);
                textCol.setLayoutParams(textLp);

                titleView = new TextView(AppListActivity.this);
                titleView.setTextSize(15);
                titleView.setId(1002);
                textCol.addView(titleView);

                pkgView = new TextView(AppListActivity.this);
                pkgView.setTextSize(11);
                pkgView.setId(1003);
                textCol.addView(pkgView);

                row.addView(textCol);

                checkBox = new CheckBox(AppListActivity.this);
                checkBox.setId(1004);
                checkBox.setFocusable(false);
                checkBox.setClickable(false);
                row.addView(checkBox);
            } else {
                row = (LinearLayout) convertView;
                iconView = (ImageView) row.findViewById(1001);
                titleView = (TextView) row.findViewById(1002);
                pkgView = (TextView) row.findViewById(1003);
                checkBox = (CheckBox) row.findViewById(1004);
            }

            final AppItem item = filteredApps.get(position);
            iconView.setImageDrawable(item.icon);
            titleView.setText(item.label);
            pkgView.setText(item.packageName);
            checkBox.setChecked(item.selected);

            row.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    item.selected = !item.selected;
                    if (item.selected) {
                        selectedPackages.add(item.packageName);
                    } else {
                        selectedPackages.remove(item.packageName);
                    }
                    saveSelection();
                    notifyDataSetChanged();
                }
            });

            return row;
        }
    }
}
