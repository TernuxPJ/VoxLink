<div align="center">
  <img src="assets/logo.png" alt="VoxLink Logo" width="148" height="148" />
  <h1>VoxLink</h1>
  <p><strong>Ultra-low-latency Phone-to-PC Virtual Microphone built in 100% Kotlin Multiplatform &amp; Compose Multiplatform.</strong></p>

  <p>
    <a href="https://github.com/oryvexofficial/VoxLink/releases/latest">
      <img src="https://img.shields.io/github/v/release/oryvexofficial/VoxLink?style=flat-square&color=0A6CFF&labelColor=0E121A" alt="Latest Release" />
    </a>
    <img src="https://img.shields.io/badge/Kotlin-2.1.20-0A6CFF?style=flat-square&labelColor=0E121A" alt="Kotlin 2.1.20" />
    <img src="https://img.shields.io/badge/Platforms-Android%20%7C%20Windows-34C759?style=flat-square&labelColor=0E121A" alt="Platforms" />
    <a href="LICENSE">
      <img src="https://img.shields.io/github/license/oryvexofficial/VoxLink?style=flat-square&color=1E2633&labelColor=0E121A" alt="MIT License" />
    </a>
    <a href="https://github.com/oryvexofficial/VoxLink/actions/workflows/release.yml">
      <img src="https://img.shields.io/github/actions/workflow/status/oryvexofficial/VoxLink/release.yml?style=flat-square&label=CI%2FCD&labelColor=0E121A" alt="Build Status" />
    </a>
  </p>
</div>

---

## Overview

**VoxLink** turns your Android phone into a studio-ready, low-latency wireless or USB microphone for Windows. Engineered in **100% Kotlin** with raw Java NIO sockets, a custom 24-byte binary PCM framing protocol, and an adaptive RFC 3550 jitter buffer, VoxLink routes crisp 16-bit PCM audio directly into Windows playback lines or Virtual Audio Cables (such as **VB-Cable**) with zero external Java runtime required.

### Platform Capabilities

| Capability | Android Sender (`:androidApp`) | Windows Receiver (`:desktopApp`) |
| :--- | :--- | :--- |
| **Audio Engine** | `AudioRecord` (`VOICE_COMMUNICATION` / `UNPROCESSED`) | `javax.sound.sampled.SourceDataLine` with VB-Cable auto-detection |
| **Sample Rates** | `16 kHz`, `44.1 kHz`, `48 kHz` (16-bit Signed Mono PCM) | Automatic sync with incoming stream + manual override |
| **Transport Modes** | Wi-Fi LAN (UDP + Auto-Discovery) & USB (ADB TCP loopback) | Simultaneous UDP LAN (`47820`), Discovery (`47822`), and USB TCP (`47821`) |
| **DSP & Live Controls** | Gain/Boost (`0..+24 dB`), Noise Gate, Soft Limiter, Instant Mute | Output Gain, Noise Gate, Mute, Adaptive Jitter Buffer Tuning |
| **Background / Persistence** | Foreground Service (`microphone` type) with live Mute & Disconnect actions | Standalone Desktop Receiver with bundled JRE (zero Java install) |
| **Live Telemetry** | Real-time dBFS meter, 24-bar waveform, RTT latency, bitrate | Real-time dBFS meter, waveform, latency, jitter, packet loss, buffer depth |

---

## Architecture

VoxLink follows a strict three-module Kotlin Multiplatform structure:

- **`:shared`** — Common binary framing protocol (`VoxPacket` / `VoxPacketCodec`), thread-safe adaptive `JitterBuffer` with RFC 3550 EWMA jitter estimation, pure-Kotlin 16-bit PCM `DspProcessor` (noise gate, gain boost, soft limiter), connection state machine, generated `BuildVersion` metadata synced from `version.properties`, and the shared minimalist obsidian Compose Multiplatform UI system (`VoxLinkTheme`, inline `VoxLinkIcons`, and reusable telemetry/control components).
- **`:androidApp`** — Android client targeting SDK 35 (`minSdk 26`). Captures live mic frames via `AndroidAudioCapture`, transmits over raw Java NIO (`DatagramChannel` / `SocketChannel`), and persists inside `VoxMicForegroundService` with lock-screen Mute and Disconnect actions.
- **`:desktopApp`** — Windows Compose Desktop receiver targeting x64. Runs concurrent NIO UDP, LAN discovery, and USB TCP listeners, feeds packets into `JitterBuffer`, and streams tuned low-latency PCM audio into any selectable Windows audio device via `WindowsAudioOutput`.

---

## Quick Start

### 1. Install VoxLink on Windows
1. Download `VoxLink-<Version>-Windows-x64-Setup.exe` (or `-Portable.zip`) from the [Latest Release](https://github.com/oryvexofficial/VoxLink/releases/latest).
2. Run the Inno Setup installer (no Java installation required — a minimal JRE is bundled).
3. *(Recommended for Discord, OBS, Zoom, Teams)* Install **[VB-Audio Virtual Cable (VB-Cable)](https://vb-audio.com/Cable/)**.
4. Open **VoxLink Receiver**, select **`CABLE Input (VB-Audio Virtual Cable)`** under **Audio Output Routing**, and click **Start Receiver**.
5. In Discord / OBS / Windows Sound Settings, choose **`CABLE Output (VB-Audio Virtual Cable)`** as your Microphone input.

### 2. Install & Connect on Android
1. Install `VoxLink-<Version>-Android-release.apk` on your Android device (Android 8.0+ / API 26+).
2. Grant **Microphone** permission (and **Notifications** on Android 13+ for live service controls).
3. **Option A — Wi-Fi LAN (Zero Config):** Ensure both devices are on the same Wi-Fi network. VoxLink automatically discovers your Windows PC on port `47822`. Tap the discovered PC (or enter `IP:47820` manually) and press **Connect**.
4. **Option B — USB (ADB Ultra-Low-Latency):** Enable USB Debugging on Android, connect via USB cable, and run on Windows:
   ```cmd
   adb reverse tcp:47821 tcp:47821
   ```
   Switch Transport Mode to **USB (ADB)** in the Android app and press **Connect**.

---

## Security & Google Play Protect Compliance

VoxLink is hardened end-to-end for transparent open-source distribution and clean Google Play Protect verification:

- **Deterministic Release Signing & Pinning:** Release builds exclusively use CI-injected release keystores (never debug or hardcoded keys) with **APK Signature Scheme v2 + v3** and automated `apksigner verify --verbose --print-certs` validation pinned against `ANDROID_EXPECTED_CERT_SHA256`.
- **Strict Least-Privilege Permissions:** Declares only `INTERNET`, `ACCESS_NETWORK_STATE`, `RECORD_AUDIO`, `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_MICROPHONE`, and `POST_NOTIFICATIONS`. Zero invasive permissions (`REQUEST_INSTALL_PACKAGES`, `QUERY_ALL_PACKAGES`, `SYSTEM_ALERT_WINDOW`, `BIND_ACCESSIBILITY_SERVICE`, `READ_PHONE_STATE`, `READ_SMS`, `READ_CONTACTS`, `MANAGE_EXTERNAL_STORAGE`).
- **Hardened Manifest & Network Config:** `android:allowBackup="false"`, `android:usesCleartextTraffic="false"`, explicit `android:exported` on every component, `android:foregroundServiceType="microphone"`, and `network_security_config.xml` enforcing HTTPS-only with system CAs (no user CA trust in release builds).
- **16 KB Page Alignment & Standard R8:** Configured with `compileSdk = 35`, `targetSdk = 35`, `packaging { jniLibs { useLegacyPackaging = false } }`, and standard R8 minification/resource shrinking with zero dynamic code loading or native runtime downloads.
- **Automated CI Audit:** Every release build runs `scripts/verify_android_manifest.py` against both source and merged manifests before publishing.

---

## Developer & CI/CD Setup

### Local Builds
```cmd
:: Run Windows Compose Desktop receiver locally
gradle :desktopApp:run

:: Build self-contained Windows distributable (with bundled JRE)
gradle :desktopApp:createDistributable

:: Build Android debug APK
gradle :androidApp:assembleDebug
```

### Required GitHub Actions Secrets
Configure the following repository secrets under **Settings → Secrets and variables → Actions** to enable zero-touch signed releases in `.github/workflows/release.yml`:

| Secret Name | Description |
| :--- | :--- |
| `ANDROID_KEYSTORE_BASE64` | Base64-encoded release `.jks` / `.keystore` file (`base64 -w 0 release.jks`) |
| `ANDROID_KEYSTORE_PASSWORD` | Password for the release keystore |
| `ANDROID_KEY_ALIAS` | Signing key alias inside the keystore |
| `ANDROID_KEY_PASSWORD` | Password for the signing key alias |
| `ANDROID_EXPECTED_CERT_SHA256` | Expected SHA-256 fingerprint of the signing certificate (hex, with or without colons) |

### Triggering a Release
- **Automatic:** Update `VERSION_NAME` / `VERSION_CODE` in `version.properties` and push to `main`.
- **One-Click Bump:** Trigger **Actions → Release VoxLink (Android + Windows) → Run workflow** and choose `patch`, `minor`, or `major`.

---

## License

Released under the [MIT License](LICENSE).
