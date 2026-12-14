#!/usr/bin/env python3
"""
Automated Android Play Protect & Least-Privilege Manifest Audit Script.
Verifies:
  1. Zero forbidden high-risk permissions.
  2. Required hardening flags: allowBackup=false, usesCleartextTraffic=false, networkSecurityConfig.
  3. Explicit android:exported on all activities, services, receivers, and providers.
  4. Valid foregroundServiceType="microphone" on microphone foreground services.
  5. Clean network_security_config.xml with cleartextTrafficPermitted="false" and no user CA trust.
"""

import sys
import xml.etree.ElementTree as ET
from pathlib import Path

ANDROID_NS = "{http://schemas.android.com/apk/res/android}"

FORBIDDEN_PERMISSIONS = {
    "android.permission.REQUEST_INSTALL_PACKAGES",
    "android.permission.QUERY_ALL_PACKAGES",
    "android.permission.SYSTEM_ALERT_WINDOW",
    "android.permission.BIND_ACCESSIBILITY_SERVICE",
    "android.permission.READ_PHONE_STATE",
    "android.permission.READ_SMS",
    "android.permission.READ_CONTACTS",
    "android.permission.MANAGE_EXTERNAL_STORAGE",
}

ALLOWED_PERMISSIONS = {
    "android.permission.INTERNET",
    "android.permission.ACCESS_NETWORK_STATE",
    "android.permission.RECORD_AUDIO",
    "android.permission.FOREGROUND_SERVICE",
    "android.permission.FOREGROUND_SERVICE_MICROPHONE",
    "android.permission.POST_NOTIFICATIONS",
}


def audit_manifest(manifest_path: Path) -> list[str]:
    errors: list[str] = []
    if not manifest_path.exists():
        return [f"Manifest not found: {manifest_path}"]

    tree = ET.parse(manifest_path)
    root = tree.getroot()

    # 1. Permissions audit
    declared = set()
    for elem in root.findall("uses-permission"):
        name = elem.attrib.get(f"{ANDROID_NS}name", "")
        declared.add(name)
        if name in FORBIDDEN_PERMISSIONS:
            errors.append(f"FORBIDDEN permission declared: {name}")
        elif name and name not in ALLOWED_PERMISSIONS:
            # Allow AndroidX internal dynamic receiver permission if present in merged manifest
            if not name.endswith(".DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION"):
                errors.append(f"Unapproved extra permission declared: {name}")

    # 2. Application hardening flags
    app = root.find("application")
    if app is None:
        errors.append("Missing <application> element")
        return errors

    if app.attrib.get(f"{ANDROID_NS}allowBackup") != "false":
        errors.append('android:allowBackup MUST be explicitly set to "false"')

    if app.attrib.get(f"{ANDROID_NS}usesCleartextTraffic") != "false":
        errors.append('android:usesCleartextTraffic MUST be explicitly set to "false"')

    if not app.attrib.get(f"{ANDROID_NS}networkSecurityConfig"):
        errors.append("android:networkSecurityConfig MUST be configured")

    # 3. Explicit android:exported on every component
    for tag in ("activity", "activity-alias", "service", "receiver", "provider"):
        for comp in app.findall(tag):
            comp_name = comp.attrib.get(f"{ANDROID_NS}name", "<unnamed>")
            exported = comp.attrib.get(f"{ANDROID_NS}exported")
            if exported not in ("true", "false"):
                errors.append(f"Component <{tag} android:name=\"{comp_name}\"> missing explicit android:exported")

            if tag == "service" and "VoxMicForegroundService" in comp_name:
                fgs_type = comp.attrib.get(f"{ANDROID_NS}foregroundServiceType", "")
                if "microphone" not in fgs_type.split("|"):
                    errors.append(f"Service {comp_name} must declare android:foregroundServiceType=\"microphone\"")

    return errors


def audit_network_security_config(nsc_path: Path) -> list[str]:
    errors: list[str] = []
    if not nsc_path.exists():
        return [f"network_security_config.xml not found: {nsc_path}"]

    text = nsc_path.read_text(encoding="utf-8")
    if 'cleartextTrafficPermitted="true"' in text:
        errors.append("network_security_config.xml MUST NOT permit cleartext traffic")
    if 'src="user"' in text:
        errors.append("network_security_config.xml MUST NOT trust user CAs in release builds")

    tree = ET.parse(nsc_path)
    root = tree.getroot()
    base = root.find("base-config")
    if base is None or base.attrib.get("cleartextTrafficPermitted") != "false":
        errors.append('<base-config cleartextTrafficPermitted="false"> is required')

    return errors


def main() -> int:
    if len(sys.argv) < 3:
        print("Usage: verify_android_manifest.py <AndroidManifest.xml> <network_security_config.xml>")
        return 2

    manifest_path = Path(sys.argv[1])
    nsc_path = Path(sys.argv[2])

    errors = audit_manifest(manifest_path) + audit_network_security_config(nsc_path)
    if errors:
        print("ANDROID PLAY PROTECT AUDIT FAILED:")
        for err in errors:
            print(f"  - {err}")
        return 1

    print(f"ANDROID PLAY PROTECT AUDIT PASSED: {manifest_path}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
