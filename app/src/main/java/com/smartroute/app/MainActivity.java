package com.smartroute.app;

import android.app.Activity;
import android.os.Bundle;
import android.content.Context;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.graphics.Typeface;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.net.InetAddress;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {
    private TextView status;
    private Button runButton;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(28, 36, 28, 24);
        page.setBackgroundColor(0xFFF5F7FB);

        TextView title = new TextView(this);
        title.setText("SmartRoute");
        title.setTextSize(30);
        title.setTypeface(null, Typeface.BOLD);
        title.setTextColor(0xFF172554);
        page.addView(title);

        TextView subtitle = new TextView(this);
        subtitle.setText("Wi-Fi and service connectivity diagnostics");
        subtitle.setTextSize(15);
        subtitle.setTextColor(0xFF475569);
        page.addView(subtitle);

        runButton = new Button(this);
        runButton.setText("RUN NETWORK CHECK");
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(-1, -2);
        bp.topMargin = 24;
        page.addView(runButton, bp);

        status = new TextView(this);
        status.setText("Ready. Tap the button to test your connection.\n\nThis app checks DNS and HTTPS reachability. It does not change your network route or bypass network restrictions.");
        status.setTextSize(16);
        status.setTextColor(0xFF1E293B);
        status.setPadding(0, 24, 0, 0);
        page.addView(status);

        TextView note = new TextView(this);
        note.setText("\nTests: general internet, Google connectivity, Instagram and Telegram host reachability. Results can vary by Wi-Fi provider and region.");
        note.setTextSize(13);
        note.setTextColor(0xFF64748B);
        page.addView(note);

        ScrollView scroll = new ScrollView(this);
        scroll.addView(page);
        setContentView(scroll);

        runButton.setOnClickListener(v -> runChecks());
    }

    private boolean hasNetwork() {
        ConnectivityManager cm = (ConnectivityManager)getSystemService(Context.CONNECTIVITY_SERVICE);
        Network n = cm == null ? null : cm.getActiveNetwork();
        NetworkCapabilities c = n == null || cm == null ? null : cm.getNetworkCapabilities(n);
        return c != null && c.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET);
    }

    private void runChecks() {
        runButton.setEnabled(false);
        status.setText("Running checks…");
        executor.execute(() -> {
            StringBuilder out = new StringBuilder();
            out.append("Network available: ").append(hasNetwork() ? "YES" : "NO").append("\n\n");
            testDns(out, "Google DNS lookup", "google.com");
            testDns(out, "Instagram DNS lookup", "www.instagram.com");
            testDns(out, "Telegram DNS lookup", "telegram.org");
            testHttps(out, "General internet", "https://connectivitycheck.gstatic.com/generate_204");
            testHttps(out, "Instagram HTTPS", "https://www.instagram.com/");
            testHttps(out, "Telegram HTTPS", "https://telegram.org/");
            runOnUiThread(() -> {
                status.setText(out.toString());
                runButton.setEnabled(true);
            });
        });
    }

    private void testDns(StringBuilder out, String label, String host) {
        try {
            InetAddress[] addresses = InetAddress.getAllByName(host);
            out.append("PASS  ").append(label).append(" (").append(addresses.length).append(" address(es))\n");
        } catch (Exception e) {
            out.append("FAIL  ").append(label).append(" — ").append(e.getClass().getSimpleName()).append("\n");
        }
    }

    private void testHttps(StringBuilder out, String label, String address) {
        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection)new URL(address).openConnection();
            connection.setConnectTimeout(7000);
            connection.setReadTimeout(7000);
            connection.setRequestMethod("GET");
            connection.setInstanceFollowRedirects(true);
            int code = connection.getResponseCode();
            out.append(code >= 200 && code < 500 ? "PASS  " : "CHECK  ")
               .append(label).append(" (HTTP ").append(code).append(")\n");
        } catch (Exception e) {
            out.append("FAIL  ").append(label).append(" — ").append(e.getClass().getSimpleName()).append("\n");
        } finally {
            if (connection != null) connection.disconnect();
        }
    }

    @Override protected void onDestroy() {
        super.onDestroy();
        executor.shutdownNow();
    }
}
