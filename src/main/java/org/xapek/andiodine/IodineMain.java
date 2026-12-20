package org.xapek.andiodine;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.FragmentTransaction;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.Menu;
import android.view.MenuItem;
import android.widget.Toast;

import org.xapek.andiodine.config.ConfigDatabase;

import java.util.Scanner;

public class IodineMain extends Activity {
    private static final String TAG = "MAIN";
    private static final int REQ_EXPORT_JSON = 4001;
    private static final int REQ_IMPORT_JSON = 4002;
    private ConfigDatabase mConfigDatabase;

    private final FragmentList fragmentList = new FragmentList();
    private final FragmentStatus fragmentStatus = new FragmentStatus();

    private final BroadcastReceiver broadcastReceiverStatusUpdates = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            Log.d(TAG, "Got intent: " + intent);
            if (IodineVpnService.ACTION_STATUS_ERROR.equals(intent.getAction())) {
                FragmentTransaction ft = getFragmentManager().beginTransaction();
                ft.replace(R.id.main_fragment_status, fragmentList);
                ft.setTransition(FragmentTransaction.TRANSIT_FRAGMENT_FADE);
                ft.commit();
            } else if (IodineVpnService.ACTION_STATUS_IDLE.equals(intent.getAction())) {
                FragmentTransaction ft = getFragmentManager().beginTransaction();
                ft.replace(R.id.main_fragment_status, fragmentList);
                ft.setTransition(FragmentTransaction.TRANSIT_FRAGMENT_FADE);
                ft.commit();
            } else if (IodineVpnService.ACTION_STATUS_CONNECT.equals(intent.getAction()) || IodineVpnService.ACTION_STATUS_CONNECTED.equals(intent.getAction())) {
                FragmentTransaction ft = getFragmentManager().beginTransaction();
                ft.replace(R.id.main_fragment_status, fragmentStatus);
                ft.setTransition(FragmentTransaction.TRANSIT_FRAGMENT_FADE);
                ft.commit();
            }
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.main);
        mConfigDatabase = new ConfigDatabase(this);
        startService(new Intent(this, IodineVpnService.class));
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.main, menu);
        return true;
    }

    @Override
    protected void onResume() {
        super.onResume();
        IntentFilter intentFilterStatusUpdates = new IntentFilter();
        intentFilterStatusUpdates.addAction(IodineVpnService.ACTION_STATUS_CONNECT);
        intentFilterStatusUpdates.addAction(IodineVpnService.ACTION_STATUS_CONNECTED);
        intentFilterStatusUpdates.addAction(IodineVpnService.ACTION_STATUS_ERROR);
        intentFilterStatusUpdates.addAction(IodineVpnService.ACTION_STATUS_IDLE);
        registerReceiver(broadcastReceiverStatusUpdates, intentFilterStatusUpdates);
        Log.d(TAG, "Request CONTROL_UPDATE");
        sendBroadcast(new Intent(IodineVpnService.ACTION_CONTROL_UPDATE));
    }

    @Override
    protected void onPause() {
        unregisterReceiver(broadcastReceiverStatusUpdates);
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        mConfigDatabase.close();
        super.onDestroy();
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        int id = item.getItemId();
        if (id == R.id.menu_main_split_tunnel) {
            startActivity(new Intent(this, AppListActivity.class));
            return true;
        } else if (id == R.id.menu_main_debug_log) {
            startActivity(new Intent(this, DebugLogActivity.class));
            return true;
        } else if (id == R.id.menu_main_export) {
            Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("application/json");
            intent.putExtra(Intent.EXTRA_TITLE, "andiodine_backup.json");
            startActivityForResult(intent, REQ_EXPORT_JSON);
            return true;
        } else if (id == R.id.menu_main_import) {
            Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("*/*");
            startActivityForResult(intent, REQ_IMPORT_JSON);
            return true;
        } else if (id == R.id.menu_main_about) {
            Scanner scanner = new Scanner(getResources().openRawResource(R.raw.license));
            scanner.useDelimiter("\\A");
            new AlertDialog.Builder(IodineMain.this)
                    .setMessage(scanner.next())
                    .setCancelable(true)
                    .create()
                    .show();
            scanner.close();
            return true;
        } else if (id == R.id.menu_main_exit) {
            sendBroadcast(new Intent(IodineVpnService.ACTION_CONTROL_DISCONNECT));
            stopService(new Intent(this, IodineVpnService.class));
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.LOLLIPOP) {
                finishAndRemoveTask();
            } else {
                finish();
            }
            new Handler(Looper.getMainLooper()).postDelayed(new Runnable() {
                @Override
                public void run() {
                    android.os.Process.killProcess(android.os.Process.myPid());
                }
            }, 400);
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK || data == null || data.getData() == null) return;
        try {
            if (requestCode == REQ_EXPORT_JSON) {
                SettingsBackupManager.exportToUri(this, data.getData());
                Toast.makeText(this, R.string.backup_export_ok, Toast.LENGTH_SHORT).show();
            } else if (requestCode == REQ_IMPORT_JSON) {
                SettingsBackupManager.importFromUri(this, data.getData());
                Toast.makeText(this, R.string.backup_import_ok, Toast.LENGTH_SHORT).show();
                recreate();
            }
        } catch (Exception e) {
            AppLogger.logForce(this, "Ошибка импорта/экспорта: " + e.getMessage());
            Toast.makeText(this, getString(R.string.backup_error) + ": " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }
}
