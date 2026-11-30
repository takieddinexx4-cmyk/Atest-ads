#!/usr/bin/env python3
"""
Converts Remove-Android-app-ads ad_patterns.json into APK ZERO Schema v2
while filtering known overly-broad defects (com.ss.android, libpag, tbs_, libnms, analytics).
"""
import json
import sys
from pathlib import Path

BLOCKED_BROAD_PREFIXES = {"com.ss.android", "libpag", "tbs_", "libtbs", "libnms", "graph.facebook.com", "unity3d.com"}


def convert(src_path: Path, dst_path: Path) -> None:
    raw = json.loads(src_path.read_text(encoding="utf-8"))
    sdks = []
    dep_map = raw.get("dependency_map", {})
    for sdk_id, entry in raw.get("sdks", {}).items():
        classes = [c for c in entry.get("smali_classes", []) if not any(b in c for b in BLOCKED_BROAD_PREFIXES)]
        domains = [d for d in entry.get("smali_urls", []) if d not in BLOCKED_BROAD_PREFIXES]
        libs = [l for l in entry.get("so_patterns", []) if not any(b in l for b in BLOCKED_BROAD_PREFIXES)]
        tier = "MEDIATION" if sdk_id in dep_map else "AD_NETWORK"
        sdks.append({
            "id": sdk_id.lower().replace(" ", "_"),
            "name": entry.get("name", sdk_id),
            "tier": tier,
            "classPrefixes": classes,
            "manifestComponents": entry.get("manifest_patterns", []),
            "permissions": entry.get("permission_patterns", []),
            "nativeLibs": libs,
            "assets": entry.get("assets_patterns", []),
            "resourcePrefixes": entry.get("res_patterns", []),
            "domains": domains,
            "initHints": [],
            "dependsOn": dep_map.get(sdk_id, []),
            "notes": "Converted from seed; requires manual tier review before shipping."
        })
    out = {
        "schemaVersion": 2,
        "dbVersion": 1,
        "sdks": sdks,
        "allowlist": {
            "classes": ["Lcom/google/android/gms/ads/identifier/AdvertisingIdClient;"],
            "permissions": ["com.google.android.gms.permission.AD_ID"],
            "domains": ["graph.facebook.com", "unity3d.com"],
            "packages": []
        }
    }
    dst_path.write_text(json.dumps(out, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")


if __name__ == "__main__":
    if len(sys.argv) != 3:
        print("Usage: python3 convert_seed_patterns.py <input_ad_patterns.json> <output_v2.json>")
        sys.exit(1)
    convert(Path(sys.argv[1]), Path(sys.argv[2]))
