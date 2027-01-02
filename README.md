<div align="center">

<img src="app/src/main/res/drawable-nodpi/adx_brand_mark.png" alt="ADX Logo" width="112" height="112" />

# ADX

**Fast, Minimal, Non-Root DNS Ad & Tracker Blocker for Android Smartphones & Android Smart TV**

Pure OLED black (`#000000`) · Zero Root · DNS-Only Local VPN · Anti-Stall Streaming Engine

[![Release](https://img.shields.io/github/v/release/bhagirathmist/adx-dns-android?style=flat-square&color=22D392&label=Latest)](https://github.com/bhagirathmist/adx-dns-android/releases/latest)
[![Platform](https://img.shields.io/badge/Android-7.0%2B%20(API%2024--36)-white?style=flat-square&logo=android&logoColor=22D392)](#supported-devices)
[![Android TV](https://img.shields.io/badge/Android%20TV-D--Pad%20%26%20Leanback-22D392?style=flat-square)](#supported-devices)
[![No Root](https://img.shields.io/badge/Root-Not%20Required-111114?style=flat-square)](#how-adx-works)
[![License: MIT](https://img.shields.io/badge/License-MIT-white?style=flat-square)](LICENSE)

</div>

---

## Download ADX (`v5.0.0`)

Both **Android Smartphones** and **Android Smart TVs** use the same universal APK (`19.35 MB`, `com.adx.dns`, debug-signed build).

| Device | Download Link | Recommended Setup |
| --- | --- | --- |
| **Android Smartphone & Tablet** | [**Download ADX APK for Smartphone (`v5.0.0`)**](https://github.com/bhagirathmist/adx-dns-android/releases/download/v5.0.0/ADX-v5.0.0-debug.apk) | Allow unknown apps → Install → Tap **Start** (strict VPN-checking apps are auto-bypassed; other OTTs stay filtered) |
| **Android TV / Google TV / TV Box** | [**Download ADX APK for Android Smart TV (`v5.0.0`)**](https://github.com/bhagirathmist/adx-dns-android/releases/download/v5.0.0/ADX-v5.0.0-debug.apk) | Sideload via USB/Downloader/ADB → Enable **Always-On VPN** (or copy **TV Private DNS ADB** command) |

> **Verify download (SHA-256):** `CBCA817CF6C2AB3E81F3C5D02EDFAED7E2B64AFC2D08BA3E7937B56D1220A378`  
> **Latest release:** [ADX v5.0.0](https://github.com/bhagirathmist/adx-dns-android/releases/tag/v5.0.0) · **All releases:** [GitHub Releases](https://github.com/bhagirathmist/adx-dns-android/releases)  
> **Upgrading:** Upgrades directly over `v4.1.0`–`v4.3.0` debug APKs. If coming from `ADX v4.0.0` (release-signed), uninstall `v4.0.0` first.

### What's New in `v5.0.0`
A ground-up VPN & DNS engine overhaul audited against AdAway and engineered to surpass standard hosts blockers on both **Android Smart TVs** and **smartphones**:
- **RFC 2308 negative-cache blocking (`NOERROR + SOA`):** Replaces raw `REFUSED` with authoritative `NOERROR + SOA` (`adx.local.invalid.`, 10s TTL) and `NXDOMAIN + SOA` so Android's `DnsResolver`, Chrome, and TV WebViews honor blocks cleanly without retrying or bypassing ADX. Adaptive anti-stall rotates `NODATA → NXDOMAIN → 0.0.0.0`.
- **AdAway-grade TUN & IPv6 reliability:** Uses RFC 5735 TEST-NET `/24` subnets (`192.0.2.0/24`, `198.51.100.0/24`, `203.0.113.0/24`) with fallback, explicit `allowFamily(AF_INET)` + `allowFamily(AF_INET6)`, and **conditional IPv6 DNS** (`2001:db8::/120`) that rebuilds automatically when IPv6 DNS arrives via SLAAC/DHCPv6 or changes across networks.
- **Real-time CNAME cloaking blocking** *(beyond AdAway)*: Inspects `CNAME` targets inside upstream DNS replies and blocks trackers disguised behind first-party subdomains (explicitly allowlisted & core playback domains stay untouched).
- **DoH canary blocking** *(beyond AdAway)*: Cleanly blocks browser/OS DoH bypass canaries (`use-application-dns.net` via `NXDOMAIN`, Apple iCloud Private Relay canaries) so clients keep using ADX.
- **Narrowly scoped OTT Core Guard:** Protects only essential playback/API/DRM subdomains instead of entire root domains, allowing ad/analytics subdomains under streaming platforms to be blocked.
- **5 parallel default filter lists:** **OISD Small**, **AdAway Official Hosts**, **StevenBlack Unified Hosts**, **Pete Lowe Ad Servers (`pgl.yoyo.org`)**, and **HaGeZi Multi Normal** download in parallel (250k domain cap per list) with expanded offline Smart TV OEM/ACR telemetry & attribution domains.
- **TV offline cold-boot recovery & TUN watchdog:** Only marks list updates complete when downloads succeed, retries missing lists immediately when network returns, and monitors `tun*` every 15s to rebuild dropped tunnels after TV sleep/wake.
- **Live Private DNS conflict warning** *(beyond AdAway)*: Shows an amber warning on Home when custom Android **Private DNS** is active at the same time as Local VPN (since Private DNS overrides `VpnService` DNS).
- **Includes all `v4.3.0` features:** 22 worldwide languages with RTL (`values` + 21 locales), in-app Language picker, Zero-VPN Private DNS Mode, surgical VPN-strict auto-bypass, and Pause 5m `tun0` drop.

---

## App Preview

<p align="center">
  <img src="screenshots/Android_Phone/05_Home_Bento_Stats_Gauge.png" alt="ADX Smartphone Pure OLED Dashboard" width="260" />
  &nbsp;&nbsp;&nbsp;
  <img src="screenshots/Android_TV/04_Home_Protected_Clean.png" alt="ADX Android TV 1080p Dashboard" width="540" />
</p>

<p align="center">
  <sub><i>Left: Android Smartphone (1080×2400 OLED UI) &nbsp;·&nbsp; Right: Android TV (1920×1080 D-pad cinema dashboard). Previews captured from pre-rename build v3.1.1; v5.0.0 adds the AdAway-parity+ DNS/VPN engine (CNAME cloaking & DoH canary blocking, RFC 2308 negative caching, TUN watchdog, Private DNS conflict banner), 22-language support with RTL, Zero-VPN Mode, and surgical VPN-strict auto-bypass.</i></sub>
</p>

---

## What Is ADX?

**ADX** is a free, open-source, **non-root** DNS-based ad, popup, and tracker blocker built specifically for **Android smartphones, tablets, and Android Smart TVs**.

Unlike heavy system-wide proxies that slow down streaming or drain battery, ADX routes **only tiny DNS lookups** through a local on-device Android `VpnService` — your actual video streams, downloads, and gaming packets travel directly over Wi-Fi, Ethernet, or mobile data at full speed.

### Key Highlights

- **Pure OLED Black (`#000000`) Design**: Minimal 8px grid, floating pill bottom dock (Phone), floating vertical capsule dock & zero-scroll 2-column dashboard (TV), tabular live numerals, and crisp D-pad remote focus rings.
- **Zero-Stall Engine (`SMART_FAST_FAIL`)**: Rejects blocked ad domains immediately with RFC 2308 `NOERROR + SOA` negative caching instead of `0.0.0.0` hangs that stall ExoPlayer/OkHttp, and adaptively rotates `NODATA → NXDOMAIN → 0.0.0.0` on rapid retry loops.
- **Live Stall Loop Detector**: Detects when an app repeatedly retries a blocked domain (`4+` times in `6s`) and surfaces a one-tap **Allow & Fix Stall** banner.
- **CDN-Aware Fast DNS (`Auto Fastest`)**: Races your Wi-Fi/ISP DNS (closest regional OTT CDN edge) against `8.8.8.8` / `1.1.1.1` with hedged failover, DoH bootstrap IPs, DoH circuit breaker, in-flight query coalescing, and a 2,048-entry Stale-While-Revalidate cache.
- **OTT Safe & Strict Profiles**: Built-in offline starter list plus 5 parallel default lists (**OISD Small**, **AdAway Official Hosts**, **StevenBlack Unified Hosts**, **Pete Lowe Ad Servers**, and **HaGeZi Multi Normal**) and optional **StreamNoAds**, **OISD Big**, **HaGeZi Multi Pro**, plus custom `https://` lists.
- **Per-App Bypass (Split Tunneling)**: Exclude any app (e.g., banking or strict DRM apps) in one tap — implemented with scoped `<queries>` rather than `QUERY_ALL_PACKAGES`.
- **Reliable Auto-Start**: Direct-Boot aware (`LOCKED_BOOT_COMPLETED`, `BOOT_COMPLETED`, `QUICKBOOT_POWERON`, `USER_UNLOCKED`) using Device-Protected Storage, plus quick links to Android's native **Always-On VPN** and battery settings.
- **Privacy First**: 100% on-device DNS filtering, zero accounts, zero remote servers, zero analytics/telemetry, HTTPS-only (`usesCleartextTraffic="false"`), and `allowBackup="false"`.

---

## Supported Devices

| Device Type | Supported Versions | Notes |
| --- | --- | --- |
| **Android Smartphones** | Android 7.0 – 16 (`minSdk 24`, `targetSdk 36`) | Portrait OLED UI, Quick Settings tile, floating pill dock |
| **Android Tablets & Foldables** | Android 7.0 – 16 | Automatically switches to wide 2-column layout (`≥ 720dp`) |
| **Android TV & Google TV** | Android TV 7.0 – 16 | Leanback launcher banner, full D-pad remote navigation |
| **Android TV Boxes & Sticks** | ARM64, ARMv7, x86, x86_64 | Pure Kotlin engine (no native `.so` ABI restrictions) |

---

## How ADX Works

```mermaid
flowchart LR
    A["Apps & Browsers on Phone / TV"] --> B["DNS Query (UDP/53)"]
    B --> C["Local On-Device VpnService (ADX)"]
    C --> D{"Allowlist / OTT Guard?"}
    D -- Yes --> E["Auto-Fastest CDN-Aware Resolver / DoH"]
    D -- No --> F{"76k+ Blocklists Match?"}
    F -- Blocked --> G["Instant REFUSED / Adaptive Anti-Stall"]
    F -- Allowed --> E
    E --> H["SWR RAM Cache (<1ms repeats)"]
    A -. "Actual 4K Video & App Traffic (bypasses VPN directly)" .-> I["Internet / OTT CDN"]
```

1. Only virtual DNS IP addresses (RFC 5735 TEST-NET `/24`, e.g. `192.0.2.2/32`, and conditional `2001:db8::2/128` when the network has IPv6 DNS) enter ADX's local VPN interface.
2. Allowed domains are resolved via your fastest available upstream DNS (ISP/router DNS raced with `8.8.8.8` / `1.1.1.1`, or encrypted DoH presets: Cloudflare, Quad9, AdGuard, Google, or custom), with real-time `CNAME` cloaking inspection on upstream replies.
3. Blocked domains receive an instant RFC 2308 negative-cache fast-fail response (`NOERROR + SOA` / `NXDOMAIN + SOA` / `0.0.0.0`) so ad SDKs don't stall playback or trigger secondary-DNS bypass retries.
4. Video segments, casting, and local LAN traffic never pass through the VPN interface.

---

## Apps & Categories Compatibility

| Category / Examples | Effectiveness | Details |
| --- | --- | --- |
| **Ad-Heavy Utility Apps & Mobile Games** | **Excellent** | Blocks third-party ad networks, SDK banners, and interstitials |
| **Web Browsers & Streaming Websites** | **Strong** | Blocks ad exchanges, pop-up networks, clickunders & redirects *(pair with Firefox + uBlock Origin or Brave for script/cosmetic overlays)* |
| **Smart TV Telemetry & Launcher Ads** | **Strong** | Blocks common ACR/telemetry & third-party TV ad domains (Roku, Samsung, LG, Xiaomi telemetry hosts) |
| **Trackers, Pixels & Analytics** | **Strong** | Blocks cross-app ad trackers across OISD / AdAway / HaGeZi lists |
| **Major OTT Apps** *(Netflix, YouTube, Prime Video, JioHotstar, SonyLIV, Zee5)* | **Partial (Trackers Only)** | Third-party trackers are blocked and core playback/DRM domains stay protected (`OTT Core Guard`). **First-party / server-side stitched video ads (SSAI)** and play-bar ad markers inside encrypted DRM streams come from the same video CDN and **cannot** be removed by DNS alone without root or ad-free plans. |
| **Banking / UPI / Strict VPN-Checking Apps** | **Bypass Supported** | Use **App Bypass** to exclude any app with a single tap |

---

## Quick Installation & Auto-Start Setup

### Android Smartphone
1. Download and install [**ADX-v5.0.0-debug.apk**](https://github.com/bhagirathmist/adx-dns-android/releases/download/v5.0.0/ADX-v5.0.0-debug.apk) *(upgrades directly over `v4.1.0`–`v4.3.0`; uninstall `v4.0.0` or earlier `ShieldDNS` builds first)*.
2. Open **ADX**, tap **Start**, and approve Android's local VPN prompt.
3. Go to **Android Settings → Network & Internet → Private DNS** and set it to **Off** so apps route DNS through ADX *(ADX displays an amber warning on Home if Private DNS is overriding Local VPN; or use **Zero-VPN Mode** inside ADX Settings for strict streaming & banking apps)*.
4. *(Recommended)* Open **Always-On VPN** from ADX and enable **Always-on VPN** for ADX so it starts automatically on reboot.

### Android Smart TV / TV Box
1. Sideload [**ADX-v5.0.0-debug.apk**](https://github.com/bhagirathmist/adx-dns-android/releases/download/v5.0.0/ADX-v5.0.0-debug.apk) via USB, Downloader, or ADB:
   ```powershell
   adb install ADX-v5.0.0-debug.apk
   ```
2. Launch **ADX** from your TV Apps row, press **OK** on the Shield button, and approve the VPN prompt.
3. Open **Always-On VPN** inside ADX (or if your TV hides the VPN menu, run once via ADB):
   ```powershell
   adb shell cmd connectivity set-always-on-vpn com.adx.dns
   ```
4. Open **Filters → Update Lists** once online to keep all 5 default lists (**OISD Small**, **AdAway Official Hosts**, **StevenBlack Unified Hosts**, **Pete Lowe Ad Servers**, and **HaGeZi Multi Normal**) fresh.

---

## Frequently Asked Questions (FAQ)

<details>
<summary><b>1. What is ADX and what is it for?</b></summary>

ADX is a lightweight, open-source Android app that blocks third-party ads, pop-up domains, trackers, and Smart TV telemetry system-wide using on-device DNS filtering — without rooting your device or routing your traffic through a remote VPN server.
</details>

<details>
<summary><b>2. Does ADX require root access?</b></summary>

No. ADX uses Android's official built-in `VpnService` API locally on your device to intercept only DNS requests. No root, bootloader unlock, or custom ROM is needed.
</details>

<details>
<summary><b>3. Will ADX slow down my internet or 4K OTT video streaming?</b></summary>

No. ADX uses DNS-only routing — actual video streams, downloads, and LAN casting bypass the VPN tunnel completely. Its `Auto Fastest` mode races your local ISP DNS (for nearest CDN edges) and caches lookups in RAM, while `SMART_FAST_FAIL` avoids `0.0.0.0` hangs that stall players like ExoPlayer.
</details>

<details>
<summary><b>4. Which devices and Android versions are supported?</b></summary>

Any phone, tablet, foldable, Android TV, Google TV, or Android TV box running **Android 7.0 (API 24) through Android 16 (API 36)** across ARM64, ARMv7, x86, and x86_64.
</details>

<details>
<summary><b>5. Why do some video ads still appear on YouTube, Netflix, Prime Video, JioHotstar, or SonyLIV?</b></summary>

Those native apps stitch ads into the **same encrypted HTTPS/DRM video streams (SSAI)** and CDN domains as the movie or show. No non-root DNS blocker can strip same-stream video ads or play-bar ad markers without breaking playback or violating DRM. ADX blocks third-party ad/tracker domains while keeping core playback smooth; official ad-free tiers are required for zero ads inside DRM native apps.
</details>

<details>
<summary><b>6. Why does Google Play Protect show a warning when installing the APK?</b></summary>

Google Play Protect commonly flags newly sideloaded APKs outside Google Play that use `VpnService` + boot auto-start until the app gains reputation or is reviewed. ADX uses HTTPS only, disables backups, and removes high-risk permissions (`QUERY_ALL_PACKAGES` and `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`). Release `v4.0.0` is signed with a private 2048-bit RSA release key (`v2`/`v3` signing); `v5.0.0` is published as a debug-signed build until rebuilt with your private `keystore.properties`. You can verify the APK's SHA-256 checksum above or build it yourself from source.
</details>

<details>
<summary><b>7. What should I do if an app refuses to load or stops working while ADX is ON?</b></summary>

1. Check the **Home** banner or **Activity (Log)** tab for a **Stall Loop** warning and tap **Allow** on the domain.
2. Switch **Profile** to **OTT Safe** or change **Block Response Mode** (`Smart Fast-Fail`, `REFUSED`, `NXDOMAIN`, `NODATA`).
3. Add that specific app to **App Bypass** (Split Tunneling), or tap **Pause 5m** for a quick test.
</details>

---

## Community, Comments & Feedback

Found a bug, a broken domain, or want to suggest an improvement or filter list?

- **Comments & Q&A:** [Join GitHub Discussions →](https://github.com/bhagirathmist/adx-dns-android/discussions)
- **Report a Bug:** [Open a Bug Report →](https://github.com/bhagirathmist/adx-dns-android/issues/new?template=bug_report.md)
- **Request Allowlist / Feature:** [Submit a Request →](https://github.com/bhagirathmist/adx-dns-android/issues/new?template=allowlist_or_feature.md)
- **Security Issues:** See [SECURITY.md](SECURITY.md)

---

## Build from Source

```bash
git clone https://github.com/bhagirathmist/adx-dns-android.git
cd adx-dns-android
```

1. Create `local.properties` pointing to your Android SDK (`sdk.dir=...`).
2. Create a local release keystore + `keystore.properties` *(both are `.gitignore`d — never commit keys)*:
   ```properties
   storeFile=adx-release.jks
   storePassword=YOUR_STORE_PASSWORD
   keyAlias=adx-release
   keyPassword=YOUR_KEY_PASSWORD
   ```
3. Run unit tests & build the R8-minified APK:
   ```powershell
   .\gradlew.bat testDebugUnitTest assembleRelease
   ```
   *(On Windows networks with slow IPv6, set `$env:JAVA_TOOL_OPTIONS="-Djava.net.preferIPv4Stack=true"`.)*

---

## License

Released under the [MIT License](LICENSE).
