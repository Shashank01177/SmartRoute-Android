# SmartRoute

SmartRoute is a minimal Android WireGuard client for automatic full-device VPN routing.

## 📥 Download SmartRoute APK

**Direct APK download:**  
https://github.com/Shashank01177/SmartRoute-Android/releases/latest/download/SmartRoute.apk

Copy the link above or tap it to download the latest published APK directly. The link becomes available after a successful GitHub Actions build publishes a release.

## What it does
- Imports a standard WireGuard `.conf` file.
- Requests Android VPN permission.
- Starts and stops a real WireGuard tunnel using the official embeddable WireGuard tunnel library.
- Routes all phone traffic through the tunnel when connected, based on the imported configuration.
- Attempts to reconnect after the default network returns while the app process is alive.

## Required server configuration
SmartRoute does not include or create a VPN server. You must supply a valid WireGuard client configuration from a server you control or a trusted VPN provider. The peer must allow full-device routing, normally with `AllowedIPs = 0.0.0.0/0, ::/0` (IPv4 full-route is required by the current import check).

The configuration contains private key material. It is saved in this app's private preferences on the phone and is not sent to this repository by the app. Do not commit your personal `.conf` file, private key, or server credentials to GitHub.

## Build APK manually
1. Open the repository's **Actions** tab.
2. Select **Build SmartRoute APK**.
3. When the run finishes successfully, open it and download the `SmartRoute-debug-apk` artifact if you need the workflow artifact instead of the Release download.
4. Extract the ZIP and install `app-debug.apk` on your Android phone. Allow installation from your browser/files app if Android asks.

The workflow also runs automatically after pushes to `main`.

## Limitations
- This is a VPN tunnel client, not an automatic detector of which individual apps are throttled.
- All phone traffic is routed through the tunnel while connected; there is no per-app selection.
- A VPN cannot fix weak Wi-Fi signal or insufficient internet capacity. The network must allow the WireGuard server endpoint and UDP traffic.
- Reconnection is best-effort while Android keeps the app process alive. Android battery/background restrictions may affect it.

## License
WireGuard's embedded tunnel library is Apache-2.0. See the upstream WireGuard Android project for its license and notices.
