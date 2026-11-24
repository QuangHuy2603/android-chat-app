"""App-only preference / process restart probes; always restore owner's exact theme."""
import json
import subprocess
from pathlib import Path

ROOT = Path(__file__).resolve().parent
ADB = 'C:/Users/huy/AppData/Local/Android/Sdk/platform-tools/adb.exe'
SERIAL = 'R58N221253X'
PACKAGE = 'vn.edu.hcmute.androidchat'
original = json.loads((ROOT / 'theme-root-preference.json').read_text())['restored']
assert original in ['LIGHT', 'DARK', 'SYSTEM']
results = []

def probe(label, expected, set_theme=None):
    args = [ADB, '-s', SERIAL, 'shell', 'am', 'instrument', '-w', '-r', '-e', 'class',
            PACKAGE + '.ThemeColdStartProbeTest', '-e', 'expectedTheme', expected]
    if set_theme:
        args += ['-e', 'setTheme', set_theme]
    args += [PACKAGE + '.test/androidx.test.runner.AndroidJUnitRunner']
    p = subprocess.run(args, capture_output=True, timeout=90)
    output = p.stdout.decode(errors='replace') + p.stderr.decode(errors='replace')
    (ROOT / ('cold_' + label + '.txt')).write_text(output, encoding='utf-8')
    assert p.returncode == 0 and 'OK (1 test)' in output, 'Cold probe failed: ' + label
    results.append({'probe': label, 'expected': expected, 'PASS': True})
    print(label + ': PASS', flush=True)

try:
    for choice in ['LIGHT', 'DARK']:
        probe('set_' + choice.lower(), choice, choice)
        subprocess.run([ADB, '-s', SERIAL, 'shell', 'am', 'force-stop', PACKAGE], check=True, timeout=20)
        probe('verify_' + choice.lower() + '_after_force_stop', choice)
finally:
    probe('restore_original', original, original)
    (ROOT / 'cold-start-results.json').write_text(json.dumps({
        'original': original, 'restored': original, 'probes': results,
        'systemSettingsChanged': False
    }, indent=2), encoding='utf-8')
