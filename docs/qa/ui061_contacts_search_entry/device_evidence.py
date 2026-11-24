"""Reuse UI06 private-input/read-only evidence workflow; keep UI06 artifacts unchanged."""
import importlib.util
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent
source = ROOT.parent / 'ui06_unified_search' / 'device_evidence.py'
spec = importlib.util.spec_from_file_location('ui06_evidence', source)
module = importlib.util.module_from_spec(spec)
# Load definitions without executing its command branch.
command = sys.argv[1]
sys.argv[1] = 'definitions_only'
spec.loader.exec_module(module)
sys.argv[1] = command
module.ROOT = ROOT
code = source.read_text()
branch = code[code.index("if sys.argv[1]=='stage':"):]
exec(compile(branch, str(source), 'exec'), module.__dict__)
if command == 'collect':
    for name in ['ui061_contacts_light', 'ui061_contacts_dark']:
        data = module.adb('exec-out', 'run-as', 'vn.edu.hcmute.androidchat', 'cat', 'cache/' + name + '.png')
        assert data.startswith(b'\x89PNG')
        (ROOT / 'screenshots' / (name + '.png')).write_bytes(data)
    print('Collected Contacts Light/Dark live screenshots')
