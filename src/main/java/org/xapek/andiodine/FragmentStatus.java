package org.xapek.andiodine;

import android.app.AlarmManager;
import android.app.Fragment;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.View.OnClickListener;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ScrollView;
import android.widget.TextView;

public class FragmentStatus extends Fragment implements OnClickListener {
    private static final String TAG = "FRAGMENT_STATUS";
    private TextView mLogmessages;
    private Button mButtonCancel;
    private TextView mTextViewStatus;
    private ScrollView mScrollview;

    private final BroadcastReceiver broadcastReceiverStatusUpdates = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            Log.d(TAG, "Got intent: " + intent);
            if (IodineVpnService.ACTION_STATUS_CONNECT.equals(intent.getAction())) {
                mTextViewStatus.setText(R.string.connect);
            } else if (IodineVpnService.ACTION_STATUS_CONNECTED.equals(intent.getAction())) {
                String ip = IodineClient.getIp();
                int netbits = IodineClient.getNetbits();
                int mtu = IodineClient.getMtu();
                mTextViewStatus.setText(getString(R.string.vpnservice_connected_with_info, ip, netbits, mtu));
            } else if (IodineVpnService.ACTION_STATUS_DISCONNECT.equals(intent.getAction())) {
                mTextViewStatus.setText(R.string.disconnect);
            } else if (IodineVpnService.ACTION_STATUS_ERROR.equals(intent.getAction())) {
                mTextViewStatus.setText(R.string.error);
            } else if (IodineVpnService.ACTION_STATUS_IDLE.equals(intent.getAction())) {
                mTextViewStatus.setText(R.string.idle);
            }
        }
    };

    private final BroadcastReceiver broadcastReceiverLogMessages = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (IodineClient.ACTION_LOG_MESSAGE.equals(intent.getAction())) {
                final String newLogEntry = intent.getStringExtra(IodineClient.EXTRA_MESSAGE);
                if (!".".equals(newLogEntry))
                    mLogmessages.append("\n");
                mLogmessages.append(newLogEntry);
                mScrollview.fullScroll(View.FOCUS_DOWN);
            }
        }
    };

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_status, container, false);
        mButtonCancel = (Button) view.findViewById(R.id.status_button_cancel);
        mButtonCancel.setOnClickListener(this);
        mTextViewStatus = (TextView) view.findViewById(R.id.status_textview_status);
        mLogmessages = (TextView) view.findViewById(R.id.status_textview_logmessages);
        mScrollview = (ScrollView) view.findViewById(R.id.status_scrollview);
        return view;
    }

    @Override
    public void onResume() {
        super.onResume();
        IntentFilter intentFilterStatusUpdates = new IntentFilter();
        intentFilterStatusUpdates.addAction(IodineVpnService.ACTION_STATUS_CONNECT);
        intentFilterStatusUpdates.addAction(IodineVpnService.ACTION_STATUS_CONNECTED);
        intentFilterStatusUpdates.addAction(IodineVpnService.ACTION_STATUS_DISCONNECT);
        intentFilterStatusUpdates.addAction(IodineVpnService.ACTION_STATUS_ERROR);
        intentFilterStatusUpdates.addAction(IodineVpnService.ACTION_STATUS_IDLE);
        getActivity().registerReceiver(broadcastReceiverStatusUpdates, intentFilterStatusUpdates);

        IntentFilter intentFilterLogMessages = new IntentFilter();
        intentFilterLogMessages.addAction(IodineClient.ACTION_LOG_MESSAGE);
        getActivity().registerReceiver(broadcastReceiverLogMessages, intentFilterLogMessages);

        getActivity().sendBroadcast(new Intent(IodineVpnService.ACTION_CONTROL_UPDATE));
    }

    @Override
    public void onPause() {
        getActivity().unregisterReceiver(broadcastReceiverLogMessages);
        getActivity().unregisterReceiver(broadcastReceiverStatusUpdates);
        super.onPause();
    }

    @Override
    public void onClick(View view) {
        if (view == mButtonCancel) {
            mButtonCancel.setEnabled(false);
            mTextViewStatus.setText(R.string.disconnect);
            final Context appContext = getActivity().getApplicationContext();
            appContext.sendBroadcast(new Intent(IodineVpnService.ACTION_CONTROL_DISCONNECT));

            new Handler(Looper.getMainLooper()).postDelayed(new Runnable() {
                @Override
                public void run() {
                    try {
                        Intent restartIntent = new Intent(appContext, IodineMain.class);
                        restartIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                        int flags = PendingIntent.FLAG_CANCEL_CURRENT;
                        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
                            flags |= PendingIntent.FLAG_IMMUTABLE;
                        }
                        PendingIntent pendingIntent = PendingIntent.getActivity(appContext, 1001, restartIntent, flags);
                        AlarmManager am = (AlarmManager) appContext.getSystemService(Context.ALARM_SERVICE);
                        if (am != null) {
                            am.set(AlarmManager.RTC, System.currentTimeMillis() + 300, pendingIntent);
                        }
                    } catch (Exception ignored) {
                    }
                    android.os.Process.killProcess(android.os.Process.myPid());
                }
            }, 500);
        }
    }
}
