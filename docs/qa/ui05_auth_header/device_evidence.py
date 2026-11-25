"""QA-only private input staging and non-secret device evidence collection."""
import json,subprocess,sys
from pathlib import Path
ADB='C:/Users/huy/AppData/Local/Android/Sdk/platform-tools/adb.exe'
OUT=Path(__file__).resolve().parent
PRIVATE=Path('C:/Users/huy/AppData/Local/AndroidChatQA/manual-demo-accounts/credentials.json')
def adb(*args,input=None):
 p=subprocess.run([ADB,'-s','R58N221253X',*args],capture_output=True,input=input,timeout=45)
 assert p.returncode==0,'ADB evidence operation failed';return p.stdout
if sys.argv[1]=='stage':
 accounts={a['userId']:a for a in json.loads(PRIVATE.read_text())['accounts']}
 assert accounts[17]['email']=='demo01@example.invalid' and accounts[18]['email']=='demo02@example.invalid'
 data={'demoA':{k:accounts[17][k] for k in ['email','password','userId']},'demoB':{k:accounts[18][k] for k in ['email','password','userId']}}
 adb('shell','run-as','vn.edu.hcmute.androidchat','sh','-c',"'cat > cache/ui05-private-input.json'",input=json.dumps(data).encode())
 assert json.loads(adb('exec-out','run-as','vn.edu.hcmute.androidchat','cat','cache/ui05-private-input.json'))==data
 print('Private demo input staged; no API/database mutations')
elif sys.argv[1]=='collect':
 (OUT/'screenshots').mkdir(exist_ok=True)
 names=['login_password_hidden','login_password_visible','register_password_hidden','chat_header_demo01','chat_header_demo02','chat_header_light','chat_header_dark','chat_header_long_light','chat_header_long_dark']
 for name in names:
  data=adb('exec-out','run-as','vn.edu.hcmute.androidchat','cat','cache/'+name+'.png')
  assert data.startswith(b'\x89PNG'),name;(OUT/'screenshots'/(name+'.png')).write_bytes(data)
 for name in ['ui05-live-device-results.json','theme-root-preference.json']:
  data=json.loads(adb('exec-out','run-as','vn.edu.hcmute.androidchat','cat','cache/'+name))
  (OUT/name).write_text(json.dumps(data,indent=2))
 adb('shell','run-as','vn.edu.hcmute.androidchat','sh','-c',"'test ! -e cache/ui05-private-input.json'")
 print('Collected nine screenshots and restore metadata; private input removed')
