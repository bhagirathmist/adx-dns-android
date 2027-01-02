# Security Policy

## Privacy & Security Architecture

- **100% On-Device Filtering**: All DNS inspection happens locally inside Android's `VpnService`. ADX operates no backend server and collects no analytics, telemetry, crash logs, or user data.
- **Minimal Permissions**: Uses scoped `<queries>` instead of `QUERY_ALL_PACKAGES`, does not request `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`, disables Android backup (`allowBackup="false"`), and enforces HTTPS-only network traffic (`usesCleartextTraffic="false"` with `network_security_config.xml`).
- **Signing Verification**: Official releases are signed with APK Signature Scheme v2 + v3 using a private 2048-bit RSA key (`CN=ADX, OU=Mobile, O=ADX, C=IN`).
  - **Certificate SHA-256 (release key):** `613960b2a274c65c05f78963f9778b262ab64ac2b0ab3b0da59892b0c9e5fc33`
  - **v5.0.0 Debug APK SHA-256:** `CBCA817CF6C2AB3E81F3C5D02EDFAED7E2B64AFC2D08BA3E7937B56D1220A378`
  - **v4.3.0 Debug APK SHA-256:** `740E50E25FFB0270996D9C747339A5CB26C93572C253BABFE0A372BBCD171208`
  - **v4.2.1 Debug APK SHA-256:** `470E5B8BFF61AF5E25A4B1F0D5FECB6169C87F0AB8434FD8DA4063DCB67AAB88`
  - **v4.2.0 Debug APK SHA-256:** `BA7B5771D127C25AC0FE9DD17F322DEDD1CECC6E64C6DE8E987FE320CBD6F6B9`
  - **v4.0.0 Release APK SHA-256:** `F351FB84B13576F77A26C1C72080E026292B17300624306D48D20BFB0C25F931`

## Reporting a Vulnerability

If you discover a security vulnerability, crash vector, or DNS-handling flaw, please do not disclose it publicly right away. Report it via GitHub's **Security → Report a vulnerability** tab (if enabled) or open a minimal issue asking for a private contact.
