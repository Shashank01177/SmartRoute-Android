package com.smartroute.app;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.net.VpnService;
import android.os.Bundle;
import android.graphics.Typeface;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.NetworkRequest;
import android.net.Uri;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.wireguard.android.backend.GoBackend;
import com.wireguard.android.backend.Tunnel;
import com.wireguard.android.backend.Tunnel.State;
import com.wireguard.config.Config;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.StringReader;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {
    private static final int PICK_CONFIG = 41;
    private static final int VPN_PERMISSION = 42;
    private static final String PREFS = "smartroute_settings";
    private static final String CONFIG_KEY = "wireguard_config";

    private TextView status;
    private Button connectButton;
    private Button importButton;
    private GoBackend backend;
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private boolean wantsConnection = false;
    private boolean permissionPending = false;

    private final Tunnel tunnel = new Tunnel() {
        @Override public String getName() { return "SmartRoute"; }
        @Override public void onStateChange(State newState) {
            runOnUiThread(() -> showState(newState == State.UP));
        }
    };

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        backend = new GoBackend(this);
        buildUi();
        String saved = getPreferences(Context.MODE_PRIVATE).getString(CONFIG_KEY, null);
        if (saved == null) {
            status.setText("Import a WireGuard .conf file to set up your secure route. No server is configured yet.");
            connectButton.setEnabled(false);
        } else {
            status.setText("Configuration saved. Tap Connect to start automatic full-device routing.");
            connectButton.setEnabled(true);
        }
        registerReconnectListener();
    }

    private void buildUi() {
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setGravity(Gravity.CENTER_HORIZONTAL);
        page.setPadding(28, 44, 28, 28);
        page.setBackgroundColor(0xFFF5F7FB);

        TextView title = new TextView(this);
        title.setText("SmartRoute");
        title.setTextSize(30);
        title.setTypeface(null, Typeface.BOLD);
        title.setTextColor(0xFF172554);
        page.addView(title);

        TextView subtitle = new TextView(this);
        subtitle.setText("Automatic encrypted routing");
        subtitle.setTextSize(15);
        subtitle.setTextColor(0xFF475569);
        page.addView(subtitle);

        status = new TextView(this);
        status.setText("Preparing VPN…");
        status.setTextSize(16);
        status.setTextColor(0xFF1E293B);
        status.setPadding(0, 36, 0, 28);
        page.addView(status);

        connectButton = new Button(this);
        connectButton.setText("CONNECT");
        page.addView(connectButton, new LinearLayout.LayoutParams(-1, -2));

        importButton = new Button(this);
        importButton.setText("IMPORT VPN CONFIGURATION");
        page.addView(importButton, new LinearLayout.LayoutParams(-1, -2));

        TextView note = new TextView(this);
        note.setText("\nSmartRoute sends all phone traffic through your WireGuard server while connected. Import a trusted .conf file. Your configuration is stored on this phone and is not uploaded by SmartRoute.");
        note.setTextSize(13);
        note.setTextColor(0xFF64748B);
        page.addView(note);

        setContentView(page);
        connectButton.setOnClickListener(v -> toggleConnection());
        importButton.setOnClickListener(v -> chooseConfig());
    }

    private void chooseConfig() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        startActivityForResult(intent, PICK_CONFIG);
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == PICK_CONFIG && resultCode == RESULT_OK && data != null && data.getData() != null) {
            Uri uri = data.getData();
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(getContentResolver().openInputStream(uri)))) {
                StringBuilder text = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) text.append(line).append('\n');
                String configText = text.toString();
                if (!configText.contains("[Interface]") || !configText.contains("[Peer]") || !configText.contains("0.0.0.0/0")) {
                    status.setText("That file does not look like a full-device WireGuard configuration. Import a trusted .conf with AllowedIPs = 0.0.0.0/0.");
                    return;
                }
                Config.parse(new BufferedReader(new StringReader(configText)));
                getPreferences(Context.MODE_PRIVATE).edit().putString(CONFIG_KEY, configText).apply();
                connectButton.setEnabled(true);
                status.setText("WireGuard configuration imported. Tap Connect.");
                Toast.makeText(this, "Configuration saved on this phone", Toast.LENGTH_SHORT).show();
            } catch (Exception e) {
                status.setText("Could not import configuration: " + e.getMessage());
            }
        } else if (requestCode == VPN_PERMISSION) {
            permissionPending = false;
            if (resultCode == RESULT_OK) startTunnel();
            else status.setText("VPN permission was not granted.");
        }
    }

    private void toggleConnection() {
        if (backend.getState(tunnel) == State.UP) {
            wantsConnection = false;
            worker.execute(() -> {
                try {
                    backend.setState(tunnel, State.DOWN, null);
                    runOnUiThread(() -> {
                        connectButton.setText("CONNECT");
                        status.setText("Disconnected.");
                    });
                } catch (Exception e) { showError(e); }
            });
            return;
        }
        String saved = getPreferences(Context.MODE_PRIVATE).getString(CONFIG_KEY, null);
        if (saved == null) {
            status.setText("Import a WireGuard configuration first.");
            return;
        }
        Intent permission = VpnService.prepare(this);
        if (permission != null) {
            permissionPending = true;
            startActivityForResult(permission, VPN_PERMISSION);
        } else startTunnel();
    }

    private void startTunnel() {
        if (permissionPending) return;
        wantsConnection = true;
        connectButton.setEnabled(false);
        status.setText("Connecting to your WireGuard server…");
        worker.execute(() -> {
            try {
                String raw = getPreferences(Context.MODE_PRIVATE).getString(CONFIG_KEY, null);
                if (raw == null) throw new IllegalStateException("No VPN configuration imported.");
                Config config = Config.parse(new BufferedReader(new StringReader(raw)));
                backend.setState(tunnel, State.UP, config);
                runOnUiThread(() -> {
                    connectButton.setEnabled(true);
                    connectButton.setText("DISCONNECT");
                    status.setText("Connected. Automatic full-device routing is active.");
                });
            } catch (Exception e) {
                wantsConnection = false;
                showError(e);
            }
        });
    }

    private void showState(boolean up) {
        connectButton.setText(up ? "DISCONNECT" : "CONNECT");
        connectButton.setEnabled(true);
        status.setText(up ? "Connected. Automatic full-device routing is active." : "Disconnected.");
    }

    private void showError(Exception e) {
        runOnUiThread(() -> {
            connectButton.setEnabled(true);
            connectButton.setText("CONNECT");
            status.setText("Connection failed: " + e.getMessage() + "\nCheck the imported server configuration and internet access.");
        });
    }

    private void registerReconnectListener() {
        if (android.os.Build.VERSION.SDK_INT < 24) return;
        ConnectivityManager cm = (ConnectivityManager)getSystemService(Context.CONNECTIVITY_SERVICE);
        if (cm == null) return;
        cm.registerDefaultNetworkCallback(new ConnectivityManager.NetworkCallback() {
            @Override public void onAvailable(Network network) {
                if (wantsConnection && backend.getState(tunnel) != State.UP) {
                    runOnUiThread(() -> status.setText("Network restored. Reconnecting…"));
                    startTunnel();
                }
            }
            @Override public void onLost(Network network) {
                if (wantsConnection) runOnUiThread(() -> status.setText("Network changed. Waiting to reconnect…"));
            }
        });
    }

    @Override protected void onDestroy() {
        super.onDestroy();
        worker.shutdown();
    }
}
