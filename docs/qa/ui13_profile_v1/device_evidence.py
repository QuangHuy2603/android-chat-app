"""UI06 evidence: private QA input, read-only DB digests, test-generated screenshots."""
import json,subprocess,sys,urllib.request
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
 def api(path,payload=None,token=None):
  headers={'Content-Type':'application/json'}
  if token: headers['Authorization']='Bearer '+token
  request=urllib.request.Request('http://127.0.0.1:18080'+path,data=None if payload is None else json.dumps(payload).encode(),headers=headers,method='GET' if payload is None else 'POST')
  with urllib.request.urlopen(request,timeout=20) as response:return json.load(response)
 for owner,key in [(17,'connectionsA'),(18,'connectionsB')]:
  account=accounts[owner]
  session=api('/auth/login',{'email':account['email'],'password':account['password'],'deviceName':'UI09 read-only baseline'})
  assert session['user']['id']==owner
  try:
   token=session['accessToken']
   phone=api('/users/me/phone-discovery',token=token)
   incoming=api('/friend-requests?direction=incoming',token=token)['items']
   outgoing=api('/friend-requests?direction=outgoing',token=token)['items']
   data[key]={'incomingIds':sorted(str(x['id']) for x in incoming if x['status']=='PENDING'),
    'outgoingIds':sorted(str(x['id']) for x in outgoing if x['status']=='PENDING'),
    'resolvedIncomingIds':sorted(str(x['id']) for x in incoming if x['status']!='PENDING'),
    'resolvedOutgoingIds':sorted(str(x['id']) for x in outgoing if x['status']!='PENDING'),
    'blockedIds':sorted(x['id'] for x in api('/users/blocked',token=token)['items']),
    'phoneVerified':phone['phoneVerified'],'discoverable':phone['discoverable']}
  finally:api('/auth/logout',{'refreshToken':session['refreshToken']},session['accessToken'])
 fixture=json.loads((PRIVATE/'ui10-fixtures.json').read_text())['accounts'][0]
 assert fixture['userId']>26 and fixture['username'].startswith('ui10_')
 data['fixture']={k:fixture[k] for k in ['email','password','userId']}
 adb('shell','run-as','vn.edu.hcmute.androidchat','sh','-c',"'cat > cache/ui13-private-input.json'",input=json.dumps(data).encode())
 assert json.loads(adb('exec-out','run-as','vn.edu.hcmute.androidchat','cat','cache/ui13-private-input.json'))==data
 (ROOT/'qa-demo-before.json').write_text(json.dumps(snapshot(),indent=2))
 print('QA private input staged; owner-scoped read-only baselines captured; diagnostic sessions revoked')
elif sys.argv[1]=='collect':
 (ROOT/'screenshots').mkdir(exist_ok=True)
 names=['profile_v1_top','profile_v1_personal_info','profile_v1_work','profile_v1_light','profile_v1_dark','settings_from_gear']
 for name in names:
  data=adb('exec-out','run-as','vn.edu.hcmute.androidchat','cat','cache/ui13_'+name+'.png')
  assert data.startswith(b'\x89PNG'),name;(ROOT/'screenshots'/(name+'.png')).write_bytes(data)
 for name in ['ui13-results.json']:
  data=json.loads(adb('exec-out','run-as','vn.edu.hcmute.androidchat','cat','cache/'+name))
  (ROOT/name).write_text(json.dumps(data,indent=2))
 before=json.loads((ROOT/'qa-demo-before.json').read_text());after=snapshot();assert before==after,'QA demo data digest changed'
 (ROOT/'qa-demo-after.json').write_text(json.dumps({'digests':after,'unchanged':True},indent=2))
 adb('shell','run-as','vn.edu.hcmute.androidchat','sh','-c',"'test ! -e cache/ui13-private-input.json'")
 print('Collected six live screenshots and restore metadata; demo profiles/relations/messages unchanged')
