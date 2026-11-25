"""Stage private QA login data and collect only UI-13.1 A71 screenshots/results."""
import json
import subprocess
import sys
import urllib.request
from pathlib import Path

ROOT = Path(__file__).resolve().parent
PRIVATE = Path("C:/Users/huy/AppData/Local/AndroidChatQA/manual-demo-accounts")
ADB = "C:/Users/huy/AppData/Local/Android/Sdk/platform-tools/adb.exe"
SERIAL = "R58N221253X"
PACKAGE = "vn.edu.hcmute.androidchat"
SCREENSHOTS = [
    "settings_top",
    "settings_bottom_logout",
    "appearance_language",
    "privacy_entry",
    "settings_dark",
]
RESULT_KEYS = [
    "settingsDisplayNameAndThreeTabBack",
    "previewRowsInert",
    "appearanceLanguageDataStoreAndLiveTheme",
    "privacyNavigation",
    "avatarBioDraftBackNoServerMutation",
    "logoutCancelKeepsQaSession",
    "logoutConfirmClearsSessionAndLeavesProfile",
    "originalSessionRestored",
    "themeLanguageRestored",
]


def adb(*args, input_bytes=None):
    result = subprocess.run(
        [ADB, "-s", SERIAL, *args], capture_output=True, input=input_bytes, timeout=45
    )
    assert result.returncode == 0, "ADB evidence operation failed: " + result.stderr.decode(errors="replace")
    return result.stdout


def stage():
    with urllib.request.urlopen("http://127.0.0.1:18080/health", timeout=8) as response:
        health = json.load(response)
    assert health.get("status") == "UP" and health.get("database") == "UP", "QA backend/database not UP"
    assert adb("get-state").decode().strip() == "device", "A71 is not online"

    credentials = json.loads((PRIVATE / "credentials.json").read_text(encoding="utf-8"))
    accounts = {int(item["userId"]): item for item in credentials["accounts"]}
    demo = accounts[17]
    assert demo["email"] == "demo01@example.invalid", "Expected QA demo01 credentials"
    payload = json.dumps({"demo": {"userId": demo["userId"], "email": demo["email"], "password": demo["password"]}}).encode()
    adb("shell", "run-as", PACKAGE, "sh", "-c", "'cat > cache/ui131-private-input.json'", input_bytes=payload)
    assert json.loads(adb("exec-out", "run-as", PACKAGE, "cat", "cache/ui131-private-input.json")) == json.loads(payload)
    print("Private demo01 test input staged in app cache; QA backend and database are UP")


def collect():
    (ROOT / "screenshots").mkdir(exist_ok=True)
    for name in SCREENSHOTS:
        data = adb("exec-out", "run-as", PACKAGE, "cat", f"cache/ui131_{name}.png")
        assert data.startswith(b"\x89PNG\r\n\x1a\n"), f"Invalid screenshot: {name}"
        (ROOT / "screenshots" / f"{name}.png").write_bytes(data)

    raw = json.loads(adb("exec-out", "run-as", PACKAGE, "cat", "cache/ui131-results.json"))
    assert all(raw.get(key) == "PASS" for key in RESULT_KEYS[:7]), "A71 UI integration result contains a failure"
    assert raw.get("originalSessionRestored") is True and raw.get("themeLanguageRestored") is True, "Device state restore failed"
    safe = {key: raw[key] for key in RESULT_KEYS}
    (ROOT / "ui131-device-results.json").write_text(json.dumps(safe, indent=2), encoding="utf-8")
    print("Collected five A71 screenshots and sanitized PASS/restore flags")


def cleanup():
    names = ["cache/ui131-private-input.json", "cache/ui131-results.json"]
    names += [f"cache/ui131_{name}.png" for name in SCREENSHOTS]
    names += ["cache/ui131_profile_v1_after_settings.png"]
    adb("shell", "run-as", PACKAGE, "rm", "-f", *names)
    print("Removed only UI-13.1 temporary QA cache files")


if len(sys.argv) != 2 or sys.argv[1] not in {"stage", "collect", "cleanup"}:
    raise SystemExit("Usage: device_evidence.py stage|collect|cleanup")

{"stage": stage, "collect": collect, "cleanup": cleanup}[sys.argv[1]]()
