package com.example.myapplication;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;

import androidx.core.content.ContextCompat;

public class NetworkReceiver extends BroadcastReceiver {

    private final INetworkCallback callback;
    private boolean lastConnected = true;

    public NetworkReceiver(INetworkCallback callback) {
        this.callback = callback;
    }

    @SuppressWarnings("deprecation")
    public void register(Context context) {
        IntentFilter filter = new IntentFilter();
        filter.addAction(ConnectivityManager.CONNECTIVITY_ACTION);
        filter.addAction(Intent.ACTION_AIRPLANE_MODE_CHANGED);
        ContextCompat.registerReceiver(context, this, filter, ContextCompat.RECEIVER_NOT_EXPORTED);
        lastConnected = isConnected(context);
        if (!lastConnected) {
            callback.onNetworkChanged(false);
        }
    }

    public void unregister(Context context) {
        try {
            context.unregisterReceiver(this);
        } catch (IllegalArgumentException e) {
            return;
        }
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        boolean connected = isConnected(context);
        if (Intent.ACTION_AIRPLANE_MODE_CHANGED.equals(intent.getAction()) && intent.getBooleanExtra("state", false)) {
            connected = false;
        }
        if (connected != lastConnected) {
            lastConnected = connected;
            callback.onNetworkChanged(connected);
        }
    }

    public static boolean isConnected(Context context) {
        ConnectivityManager manager = (ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
        if (manager == null) {
            return false;
        }
        Network network = manager.getActiveNetwork();
        if (network == null) {
            return false;
        }
        NetworkCapabilities capabilities = manager.getNetworkCapabilities(network);
        return capabilities != null && capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET);
    }
}
