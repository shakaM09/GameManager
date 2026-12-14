package com.example.myapplication;

import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

public abstract class BaseActivity extends AppCompatActivity {

    private NetworkReceiver networkReceiver;

    @Override
    protected void onStart() {
        super.onStart();
        networkReceiver = new NetworkReceiver(new INetworkCallback() {
            @Override
            public void onNetworkChanged(boolean connected) {
                String message = connected ? "Back online" : "No internet connection";
                Toast.makeText(BaseActivity.this, message, Toast.LENGTH_SHORT).show();
            }
        });
        networkReceiver.register(this);
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (networkReceiver != null) {
            networkReceiver.unregister(this);
            networkReceiver = null;
        }
    }
}
