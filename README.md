# SmartRoute

SmartRoute is an Android network diagnostics MVP.

## Current features
- Detects whether Android reports an active internet-capable network.
- Checks DNS resolution for Google, Instagram, and Telegram.
- Checks HTTPS reachability for a general connectivity endpoint, Instagram, and Telegram.
- Displays pass/fail and HTTP status results.

## Build and download
Pushes to `main` trigger the **Build SmartRoute APK** GitHub Actions workflow. Open the repository's Actions tab, select the latest successful run, and download the `SmartRoute-debug-apk` artifact. The artifact is retained for 14 days.

## Important limitations
This version is a diagnostic tool only. It does not implement a VPN, proxy, traffic interception, or selective routing, and it cannot guarantee access to services blocked by a network provider. A successful DNS/HTTPS check also does not guarantee that every feature inside an app will work.
