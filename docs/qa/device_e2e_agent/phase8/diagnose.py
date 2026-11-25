"""Read-only package diagnostics; never changes Android permission/settings state."""
import subprocess, re, json, os
from pathlib import Path
ROOT = Path(__file__).resolve().parent
OUT = ROOT / 'evidence'
OUT.mkdir(exist_ok=True)
ADB = str(Path(os.environ['LOCALAPPDATA']) / 'Android/Sdk/platform-tools/adb.exe')
def shell(command):
    r = subprocess.run([ADB, '-s', 'R58N221253X', 'shell', command], capture_output=True, encoding='utf-8', errors='replace', timeout=35)
    return r.stdout + r.stderr
result = {}
for package in ['com.google.android.documentsui', 'com.android.documentsui', 'com.android.externalstorage']:
    raw = shell('dumpsys package ' + package)
    # Omit unrelated package history and personal installed-app inventory.
    raw = raw.split('SkippingApks:')[0]
    lines = raw.splitlines()
    selected=[]
    for i,line in enumerate(lines):
        if re.search(r'codePath=|userId=|versionName=|versionCode=|signatures=|Signing|User \d+:|enabledComponents:|disabledComponents:|MANAGE_DOCUMENTS|ExternalStorageProvider|com.android.externalstorage.documents|grantUriPermissions|readPermission|writePermission|unable to find|Unable to find',line):
            selected.append(line)
        if line.strip() == 'install permissions:':
            selected.extend(lines[i:i+18])
    result[package] = '\n'.join(dict.fromkeys(selected))
commands={
 'packages': 'pm list packages -U documentsui',
 'current_user': 'am get-current-user',
 'resolve': "cmd package resolve-activity --brief --user 0 -a android.intent.action.OPEN_DOCUMENT -c android.intent.category.OPENABLE -t '*/*'",
 'provider': 'cmd package resolve-content-provider --brief --user 0 com.android.externalstorage.documents',
 'documenter_config': 'cmd overlay lookup android android:string/config_documentsUIComponent',
 'role_read': 'cmd role get-role-holders --user 0 android.app.role.SYSTEM_DOCUMENT_MANAGER',
}
for k,v in commands.items(): result[k]=shell(v).strip()
raw=shell('dumpsys package')
permission=re.search(r'Permission \[android.permission.MANAGE_DOCUMENTS\].*?(?=\n  Permission \[)',raw,re.S)
result['permission_definition']=permission.group(0) if permission else 'Not parsed'
holders=[]
for block in re.split(r'\n  Package \[',raw.split('\nPackages:\n',1)[-1].split('Hidden system packages:')[0]):
    if 'android.permission.MANAGE_DOCUMENTS: granted=true' in block:
        holders.append(block.split(']')[0].strip())
result['manage_documents_holders_dump']=holders
# PackageManager's documenter choice is diagnostic, not an Android role mutation.
result['known_documenter_lines']=[l.strip() for l in raw.splitlines() if re.search(r'^\s*(Documenter:|Documents UI:|Known Packages:|DocumentsUI:|documenter=)',l,re.I)]
(OUT/'system-diagnostics.json').write_text(json.dumps(result,ensure_ascii=False,indent=2),encoding='utf-8')
print(json.dumps({k:v for k,v in result.items() if k not in ['com.google.android.documentsui','com.android.externalstorage']},ensure_ascii=False,indent=2))
