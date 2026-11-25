"""UI06 evidence: private QA input, read-only DB digests, test-generated screenshots."""
import json,subprocess,sys
from pathlib import Path
ROOT=Path(__file__).resolve().parent
PRIVATE=Path('C:/Users/huy/AppData/Local/AndroidChatQA/manual-demo-accounts')
ADB='C:/Users/huy/AppData/Local/Android/Sdk/platform-tools/adb.exe'
def adb(*args,input=None):
 p=subprocess.run([ADB,'-s','R58N221253X',*args],capture_output=True,input=input,timeout=40)
 assert p.returncode==0,'ADB evidence operation failed';return p.stdout

def snapshot():
 sql=(ROOT.parent/'ui05_auth_header/qa_snapshot.sql').read_text()
 p=subprocess.run(['docker','exec','android-chat-qa-postgres','psql','-U','postgres','-d','android_chat_qa','-At','-v','ON_ERROR_STOP=1','-c',sql],capture_output=True)
 assert p.returncode==0,'QA read-only snapshot failed'
 result=json.loads(p.stdout)
 q=subprocess.run(['docker','exec','android-chat-qa-postgres','psql','-U','postgres','-d','android_chat_qa','-At','-c',"SELECT md5(COALESCE(jsonb_agg(to_jsonb(c) ORDER BY call_id)::text,'[]')) FROM call_sessions c"],capture_output=True,check=True)
 result['call_sessions_digest']=q.stdout.decode().strip()
 return result

if sys.argv[1]=='stage':
 accounts={a['userId']:a for a in json.loads((PRIVATE/'credentials.json').read_text())['accounts']}
 assert accounts[17]['email']=='demo01@example.invalid' and accounts[18]['email']=='demo02@example.invalid'
 data={'demoA':{k:accounts[17][k] for k in ['email','password']},'demoB':{k:accounts[18][k] for k in ['email','password']}}
 fixtures=PRIVATE/'ui04-fixtures.json'
 if fixtures.is_file():
  peer=json.loads(fixtures.read_text())['accounts'][1]
  if peer['userId']>26 and peer['username'].startswith('ui04_') and peer.get('qaPhone'):
   data.update(visiblePhone=peer['qaPhone'],phoneUserId=peer['userId'])
 adb('shell','run-as','vn.edu.hcmute.androidchat','sh','-c',"'cat > cache/ui06-private-input.json'",input=json.dumps(data).encode())
 assert json.loads(adb('exec-out','run-as','vn.edu.hcmute.androidchat','cat','cache/ui06-private-input.json'))==data
 (ROOT/'qa-demo-before.json').write_text(json.dumps(snapshot(),indent=2))
 print('QA private input staged; read-only demo snapshot captured; no backend data mutations')
elif sys.argv[1]=='collect':
 (ROOT/'screenshots').mkdir(exist_ok=True)
 names=['chat_idle','contacts_idle','calls_idle','profile_idle','chat_idle_dark','contacts_idle_dark','calls_idle_dark','profile_idle_dark','search_active','search_keyboard','search_dark','plus_menu','plus_menu_dark']
 for name in names:
  data=adb('exec-out','run-as','vn.edu.hcmute.androidchat','cat','cache/ui081_'+name+'.png')
  assert data.startswith(b'\x89PNG'),name;(ROOT/'screenshots'/(name+'.png')).write_bytes(data)
 for name in ['ui06-live-results.json','theme-root-preference.json']:
  data=json.loads(adb('exec-out','run-as','vn.edu.hcmute.androidchat','cat','cache/'+name))
  (ROOT/name).write_text(json.dumps(data,indent=2))
 before=json.loads((ROOT/'qa-demo-before.json').read_text());after=snapshot();assert before==after,'QA demo data digest changed'
 (ROOT/'qa-demo-after.json').write_text(json.dumps({'digests':after,'unchanged':True},indent=2))
 adb('shell','run-as','vn.edu.hcmute.androidchat','sh','-c',"'test ! -e cache/ui06-private-input.json'")
 print('Collected 13 live screenshots and restore metadata; demo profiles/relations/messages unchanged')
