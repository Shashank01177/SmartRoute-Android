package com.smartroute.app;

import android.app.Activity;
import android.os.Bundle;
import android.content.Context;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.wifi.WifiManager;
import android.net.wifi.WifiInfo;
import android.graphics.Typeface;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.net.InetAddress;
import java.net.HttpURLConnection;
import java.net.Socket;
import java.net.URL;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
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
        subtitle.setText("Wi-Fi performance and service diagnostics");
        subtitle.setTextSize(15);
        subtitle.setTextColor(0xFF475569);
        page.addView(subtitle);

        runButton = new Button(this);
        runButton.setText("DIAGNOSE NETWORK");
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(-1, -2);
        bp.topMargin = 24;
        page.addView(runButton, bp);

        status = new TextView(this);
        status.setText("Ready. Connect to the Wi-Fi you want to test, then tap Diagnose Network.\n\nThe test measures connection quality and checks selected service endpoints. It does not change your network route.");
        status.setTextSize(15);
        status.setTextColor(0xFF1E293B);
        status.setPadding(0, 24, 0, 0);
        page.addView(status);

        TextView note = new TextView(this);
        note.setText("\nFor a fair comparison, run the same test on college Wi-Fi and mobile data. Speed-test results depend on the test server and current network conditions.");
        note.setTextSize(13);
        note.setTextColor(0xFF64748B);
        page.addView(note);

        ScrollView scroll = new ScrollView(this);
        scroll.addView(page);
        setContentView(scroll);
        runButton.setOnClickListener(v -> runChecks());
    }

    private void runChecks() {
        runButton.setEnabled(false);
        status.setText("Diagnosing network… This may take 20–40 seconds.");
        executor.execute(() -> {
            StringBuilder out = new StringBuilder();
            ConnectivityManager cm = (ConnectivityManager)getSystemService(Context.CONNECTIVITY_SERVICE);
            Network network = cm == null ? null : cm.getActiveNetwork();
            NetworkCapabilities caps = network == null || cm == null ? null : cm.getNetworkCapabilities(network);
            boolean connected = caps != null && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET);
            out.append("SMARTROUTE NETWORK REPORT\n");
            out.append("========================\n");
            out.append("Internet-capable network: ").append(connected ? "YES" : "NO").append("\n");
            if (caps != null) {
                out.append("Transport: ").append(caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ? "Wi-Fi" :
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) ? "Mobile data" : "Other").append("\n");
                out.append("Estimated link downstream: ").append(caps.getLinkDownstreamBandwidthKbps()).append(" Kbps\n");
                out.append("Estimated link upstream: ").append(caps.getLinkUpstreamBandwidthKbps()).append(" Kbps\n");
                if (android.os.Build.VERSION.SDK_INT >= 29) {
                    int signal = caps.getSignalStrength();
                    if (signal != Integer.MIN_VALUE) out.append("Reported signal strength: ").append(signal).append(" dBm\n");
                }
            }
            out.append("\nDNS LOOKUP TIME\n");
            testDns(out, "Google", "google.com");
            testDns(out, "Instagram website", "www.instagram.com");
            testDns(out, "Instagram media domain", "scontent.cdninstagram.com");
            testDns(out, "Telegram", "telegram.org");

            out.append("\nCONNECTION LATENCY (TCP to port 443)\n");
            measureLatency(out, "Google", "google.com");
            measureLatency(out, "Instagram", "www.instagram.com");
            measureLatency(out, "Telegram", "telegram.org");

            out.append("\nHTTPS REACHABILITY\n");
            testHttps(out, "General internet", "https://connectivitycheck.gstatic.com/generate_204");
            testHttps(out, "Instagram website", "https://www.instagram.com/");
            testHttps(out, "Instagram media host", "https://scontent.cdninstagram.com/");
            testHttps(out, "Telegram website", "https://telegram.org/");

            out.append("\nDOWNLOAD TEST\n");
            testDownload(out);

            out.append("\nINTERPRETATION\n");
            out.append("• High latency or variable timings can indicate congestion or a slow route.\n");
            out.append("• DNS failures indicate name-lookup problems for that host.\n");
            out.append("• HTTPS failures indicate that this test could not reach that endpoint.\n");
            out.append("• A slow download can indicate limited throughput, congestion, or a slow test server.\n");
            out.append("\nIMPORTANT LIMITS\n");
            out.append("This app measures from the phone; it cannot inspect college router rules or read Instagram/Telegram internal error messages. A website/media-host check does not prove every app feature is reachable. TCP checks are not a direct measurement of UDP/QUIC or packet loss.");
            runOnUiThread(() -> {
                status.setText(out.toString());
                runButton.setEnabled(true);
            });
        });
    }

    private void testDns(StringBuilder out, String label, String host) {
        long start = System.nanoTime();
        try {
            InetAddress[] addresses = InetAddress.getAllByName(host);
            long ms = (System.nanoTime() - start) / 1_000_000;
            out.append("PASS  ").append(label).append(": ").append(ms).append(" ms (")
                .append(addresses.length).append(" address(es))\n");
        } catch (Exception e) {
            out.append("FAIL  ").append(label).append(": ").append(e.getClass().getSimpleName()).append("\n");
        }
    }

    private void measureLatency(StringBuilder out, String label, String host) {
        List<Long> times = new ArrayList<>();
        int failures = 0;
        for (int i = 0; i < 3; i++) {
            long start = System.nanoTime();
            try (Socket socket = new Socket()) {
                socket.connect(new java.net.InetSocketAddress(host, 443), 4500);
                times.add((System.nanoTime() - start) / 1_000_000);
            } catch (Exception e) { failures++; }
        }
        if (times.isEmpty()) {
            out.append("FAIL  ").append(label).append(": all 3 TCP connection attempts failed\n");
        } else {
            Collections.sort(times);
            long median = times.get(times.size() / 2);
            long spread = times.get(times.size() - 1) - times.get(0);
            out.append("PASS  ").append(label).append(": median ").append(median)
                .append(" ms; timing spread ").append(spread).append(" ms; failed attempts ")
                .append(failures).append("/3\n");
        }
    }

    private void testHttps(StringBuilder out, String label, String address) {
        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection)new URL(address).openConnection();
            connection.setConnectTimeout(6000);
            connection.setReadTimeout(6000);
            connection.setRequestMethod("GET");
            connection.setInstanceFollowRedirects(true);
            connection.setRequestProperty("User-Agent", "SmartRoute-Diagnostics/1.1");
            int code = connection.getResponseCode();
            out.append(code >= 200 && code < 500 ? "PASS  " : "CHECK  ")
                .append(label).append(": HTTP ").append(code).append("\n");
        } catch (Exception e) {
            out.append("FAIL  ").append(label).append(": ").append(e.getClass().getSimpleName()).append("\n");
        } finally {
            if (connection != null) connection.disconnect();
        }
    }

    private void testDownload(StringBuilder out) {
        HttpURLConnection connection = null;
        try {
            URL url = new URL("https://speed.cloudflare.com/__down?bytes=1000000");
            connection = (HttpURLConnection)url.openConnection();
            connection.setConnectTimeout(8000);
            connection.setReadTimeout(12000);
            connection.setRequestProperty("User-Agent", "SmartRoute-Diagnostics/1.1");
            long start = System.nanoTime();
            int total = 0;
            byte[] buffer = new byte[8192];
            try (java.io.InputStream in = connection.getInputStream()) {
                int count;
                while ((count = in.read(buffer)) != -1) total += count;
            }
            double seconds = (System.nanoTime() - start) / 1_000_000_000.0;
            double mbps = seconds > 0 ? (total * 8.0 / 1_000_000.0) / seconds : 0;
            out.append("Downloaded ").append(total).append(" bytes in ")
                .append(String.format(Locale.US, "%.2f", seconds)).append(" s; measured ")
                .append(String.format(Locale.US, "%.2f", mbps)).append(" Mbps\n");
        } catch (Exception e) {
            out.append("Download test failed: ").append(e.getClass().getSimpleName())
                .append(". The speed-test host may be unavailable on this network.\n");
        } finally {
            if (connection != null) connection.disconnect();
        }
    }

    @Override protected void onDestroy() {
        super.onDestroy();
        executor.shutdownNow();
    }
}
