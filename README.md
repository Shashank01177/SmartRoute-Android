# SmartRoute

SmartRoute is an Android network diagnostics app.

## Diagnostics
- Detects whether Android reports an active internet-capable network and its transport type.
- Displays Android's estimated link bandwidth and signal strength when available.
- Times DNS lookups for Google, Instagram website/media host, and Telegram.
- Measures repeated TCP connection latency to selected HTTPS hosts, including median timing, timing spread, and failed attempts.
- Checks HTTPS reachability for general internet, Instagram website/media host, and Telegram.
- Downloads a 1 MB test payload from Cloudflare and estimates throughput.

## Build and download
Pushes to `main` trigger the **Build SmartRoute APK** GitHub Actions workflow. Open the repository's Actions tab, select the latest successful run, and download the `SmartRoute-debug-apk` artifact. The artifact is retained for 14 days.

## Important limitations
This is a diagnostic tool only. It does not implement a VPN, proxy, traffic interception, or selective routing. Measurements are from the phone and cannot inspect college router settings or read private error messages inside other apps. TCP latency tests do not directly measure UDP/QUIC performance or packet loss. The tested Instagram media hostname is only a sample and may not represent every media server used by Instagram. A successful test does not guarantee all app features will work. A failed endpoint test may also reflect server-side or regional issues rather than deliberate blocking.
