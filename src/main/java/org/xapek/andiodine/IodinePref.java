package org.xapek.andiodine;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.Toast;

import org.xapek.andiodine.config.ConfigDatabase;
import org.xapek.andiodine.config.IodineConfiguration;
import org.xapek.andiodine.config.IodineConfiguration.NameserverMode;
import org.xapek.andiodine.config.IodineConfiguration.RequestType;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

public class IodinePref extends org.xapek.andiodine.preferences.PreferenceActivity {
    public static final String EXTRA_CONFIGURATION_ID = "uuid";
    public static final String ACTION_CONFIGURATION_CHANGED = "org.xapek.andiodine.preferences.PreferenceActivity.CONFIGURATION_CHANGED";

    private static final String TAG = "PREF";
    private static final Pattern IPV4_PATTERN = Pattern.compile(
            "^((25[0-5]|2[0-4][0-9]|[01]?[0-9][0-9]?)\\.){3}(25[0-5]|2[0-4][0-9]|[01]?[0-9][0-9]?)$");

    private ConfigDatabase mConfigDatabase;
    private IodineConfiguration mIodineConfiguration;

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        getActionBar().setDisplayHomeAsUpEnabled(true);

        mConfigDatabase = new ConfigDatabase(this);
        Long configurationId = getIntent().getLongExtra(EXTRA_CONFIGURATION_ID, -1);
        if (configurationId == null || configurationId == -1) {
            mIodineConfiguration = new IodineConfiguration();
        } else {
            mIodineConfiguration = mConfigDatabase.selectById(configurationId);
            if (mIodineConfiguration == null) {
                Log.e(TAG, "No configuration with uuid: " + configurationId + " found");
                finish();
            }
        }
        setContentValues(mIodineConfiguration.getContentValues());

        // 0: Name
        addPreference(ConfigDatabase.COLUMN_CONF_NAME, getString(R.string.pref_text_name_label_short), R.string.pref_help_name, "New Connection");
        // 1: Topdomain
        addPreference(ConfigDatabase.COLUMN_CONF_TOP_DOMAIN, getString(R.string.pref_text_topdomain_label), R.string.pref_help_topdomain,
                "https://example.com");
        // 2: Password
        addPreference(ConfigDatabase.COLUMN_CONF_PASSWORD, getString(R.string.pref_text_password_label), R.string.pref_help_password, "");
        // 3: Tunnel Nameserver
        addPreference(ConfigDatabase.COLUMN_CONF_TUNNEL_NAMESERVER, getString(R.string.pref_text_tunnel_nameserver_label_or_empty),
                R.string.pref_help_tunnel_nameserver, "");
        // Nameserver Mode
        String[] nameserverModes = new String[NameserverMode.values().length];
        for (int i = 0; i < NameserverMode.values().length; i++) {
            nameserverModes[i] = NameserverMode.values()[i].name();
        }
        addPreference(ConfigDatabase.COLUMN_CONF_NAMESERVER_MODE, getString(R.string.pref_text_nameserver_mode_label),
                R.string.pref_help_nameserver_mode, nameserverModes, NameserverMode.LEAVE_DEFAULT.name());
        // 4: Nameserver
        addPreference(ConfigDatabase.COLUMN_CONF_NAMESERVER, getString(R.string.pref_text_nameserver_label), R.string.pref_help_nameserver, "");
        // Request Type
        String[] requestTypes = new String[RequestType.values().length];
        for (int i = 0; i < RequestType.values().length; i++) {
            requestTypes[i] = RequestType.values()[i].name();
        }
        addPreference(ConfigDatabase.COLUMN_CONF_REQUEST_TYPE, getString(R.string.pref_text_request_type_label), R.string.pref_help_request_type,
                requestTypes, RequestType.AUTODETECT.name());
        // Lazy Mode
        addPreference(ConfigDatabase.COLUMN_CONF_LAZY_MODE, getString(R.string.pref_text_lazy_mode_label), R.string.pref_help_lazy, true);
        // Raw Mode
        addPreference(ConfigDatabase.COLUMN_CONF_RAW_MODE, getString(R.string.pref_text_raw_mode_label), R.string.pref_help_raw, false);
        // Default Route
        addPreference(ConfigDatabase.COLUMN_CONF_DEFAULT_ROUTE, getString(R.string.pref_text_default_route_label), R.string.pref_help_default_route, true);
        // 5: Request Hostname Size
        addPreference(ConfigDatabase.COLUMN_CONF_REQUEST_HOSTNAME_SIZE,
                getString(R.string.pref_text_request_hostname_size_label), R.string.pref_request_hostname_size, "255");
        // 6: Response Fragment Size
        addPreference(ConfigDatabase.COLUMN_CONF_RESPONSE_FRAGMENT_SIZE,
                getString(R.string.pref_text_response_fragment_size_label), R.string.pref_response_fragment_size, "0");

        attachLiveValidation();
    }

    private void attachLiveValidation() {
        View rootView = getWindow().getDecorView().findViewById(android.R.id.content);
        if (!(rootView instanceof ViewGroup)) return;

        List<EditText> edits = new ArrayList<EditText>();
        collectEditTexts((ViewGroup) rootView, edits);

        for (int i = 0; i < edits.size(); i++) {
            final int index = i;
            final EditText et = edits.get(i);
            et.setOnFocusChangeListener(new View.OnFocusChangeListener() {
                @Override
                public void onFocusChange(View v, boolean hasFocus) {
                    if (!hasFocus) {
                        validateField(index, et);
                    }
                }
            });
        }
    }

    private void collectEditTexts(ViewGroup parent, List<EditText> out) {
        for (int i = 0; i < parent.getChildCount(); i++) {
            View child = parent.getChildAt(i);
            if (child instanceof EditText) {
                out.add((EditText) child);
            } else if (child instanceof ViewGroup) {
                collectEditTexts((ViewGroup) child, out);
            }
        }
    }

    private void validateField(int index, EditText et) {
        String val = et.getText() != null ? et.getText().toString() : "";
        String trimmed = val.trim();
        String error = null;

        switch (index) {
            case 0: // Имя профиля
                if (trimmed.isEmpty()) {
                    error = "Укажите имя профиля";
                }
                break;
            case 1: // Top Domain
                if (trimmed.isEmpty()) {
                    error = "Укажите делегированный NS-поддомен";
                } else if (!val.equals(trimmed)) {
                    error = "Уберите лишние пробелы в начале или конце";
                } else if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
                    error = "Укажите только домен без http:// или https://";
                } else if (!trimmed.contains(".") || "https://example.com".equalsIgnoreCase(trimmed)) {
                    error = "Введите ваш реальный NS-поддомен (например, t.domain.org)";
                }
                break;
            case 2: // Пароль
                if (!val.equals(trimmed)) {
                    error = "Внимание: есть пробел в начале или конце пароля";
                } else if (val.length() > 32) {
                    error = "Пароль длиннее 32 символов (сервер обрежет хвост)";
                }
                break;
            case 3: // Tunnel Nameserver
                if (!trimmed.isEmpty() && !IPV4_PATTERN.matcher(trimmed).matches()) {
                    error = "Введите корректный IPv4-адрес или оставьте пустым";
                }
                break;
            case 4: // Nameserver
                if (!trimmed.isEmpty() && !IPV4_PATTERN.matcher(trimmed).matches()) {
                    error = "Введите корректный IPv4-адрес (например, 10.0.0.1)";
                }
                break;
            case 5: // Request Hostname Size
                try {
                    int size = Integer.parseInt(trimmed);
                    if (size < 100 || size > 255) {
                        error = "Допустимое значение: от 100 до 255";
                    }
                } catch (NumberFormatException e) {
                    error = "Введите число от 100 до 255";
                }
                break;
            case 6: // Response Fragment Size
                try {
                    int frag = Integer.parseInt(trimmed);
                    if (frag < 0 || frag > 1400) {
                        error = "Допустимое значение: от 0 до 1400 (рекомендуется 400)";
                    }
                } catch (NumberFormatException e) {
                    error = "Введите число (0 для авто или 400)";
                }
                break;
        }

        et.setError(error);
        if (error != null) {
            Toast.makeText(this, error, Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    protected void onDestroy() {
        mConfigDatabase.close();
        super.onDestroy();
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.pref, menu);
        return super.onCreateOptionsMenu(menu);
    }

    @Override
    protected void onStop() {
        mConfigDatabase.insertOrUpdate(mIodineConfiguration.getContentValues());
        Intent intent = new Intent(ACTION_CONFIGURATION_CHANGED);
        intent.putExtra(EXTRA_CONFIGURATION_ID, mIodineConfiguration.getId());
        sendBroadcast(intent);
        super.onStop();
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        if (item.getItemId() == R.id.menu_pref_delete) {
            if (mIodineConfiguration.getId() != null) {
                mConfigDatabase.delete(mIodineConfiguration.getContentValues());
            }
            finish();
        } else if (item.getItemId() == android.R.id.home) {
            finish();
        }
        return super.onOptionsItemSelected(item);
    }
}
