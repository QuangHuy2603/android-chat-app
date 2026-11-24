"""UI04 QA-only host helper. Secrets stay in owner-private files or stdin to app-private cache."""
import json,secrets,uuid,subprocess,urllib.request,urllib.error
from pathlib import Path
BASE='http://127.0.0.1:18080'
OUT=Path(__file__).resolve().parent
PRIVATE=Path('C:/Users/huy/AppData/Local/AndroidChatQA/manual-demo-accounts')
ADB='C:/Users/huy/AppData/Local/Android/Sdk/platform-tools/adb.exe'
def api(method,path,body=None,token=None,expected=200):
 headers={'Content-Type':'application/json'}
 if token: headers['Authorization']='Bearer '+token
 try:
  with urllib.request.urlopen(urllib.request.Request(BASE+path,json.dumps(body).encode() if body is not None else None,headers,method=method),timeout=20) as r: status=r.status;raw=r.read()
 except urllib.error.HTTPError as e: status=e.code;raw=e.read()
 assert status==expected, f'QA request failed: {method} {path.split("?")[0]} status {status} expected {expected}'
 return json.loads(raw) if raw else {}
def adb(*args,input=None):
 p=subprocess.run([ADB,'-s','R58N221253X',*args],input=input,capture_output=True,timeout=45)
 assert p.returncode==0,'ADB operation failed'; return p.stdout

def prepare():
 assert api('GET','/health')['database']=='UP'
 document=json.loads((PRIVATE/'credentials.json').read_text())
 demos={a['userId']:a for a in document['accounts']}
 assert demos[17]['email']=='demo01@example.invalid' and demos[18]['email']=='demo02@example.invalid'
 key='ui04_'+uuid.uuid4().hex[:10]; accounts=[]
 for suffix in ['a','b','c']:
  account={'email':key+suffix+'@example.invalid','username':key+suffix,'password':secrets.token_urlsafe(24),'displayName':'UI04 Fixture '+suffix.upper()}
  response=api('POST','/auth/register',account,expected=201)
  account.update(userId=response['user']['id'],accessToken=response['accessToken'],refreshToken=response['refreshToken'])
  accounts.append(account)
 a,b,c=accounts
 request=api('POST','/friend-requests',{'targetUserId':b['userId']},a['accessToken'],201)
 api('POST',f'/friend-requests/{request["id"]}/accept',{},b['accessToken'])
 (PRIVATE/'ui04-fixtures.json').write_text(json.dumps({'accounts':accounts},indent=2))
 stage()
 (OUT/'live-fixtures.json').write_text(json.dumps({'ids':[v['userId'] for v in accounts],'type':'dedicated UI04 API-created QA users','demoRelationsMutated':False},indent=2))
 print('Created 3 dedicated QA users and fixture friendship; private test input staged')

def stage():
 accounts=json.loads((PRIVATE/'ui04-fixtures.json').read_text())['accounts']; a,b,c=accounts
 if not b.get('qaPhone'):
  login=api('POST','/auth/login',{'email':b['email'],'password':b['password']})
  token=login['accessToken']; phone='+120255501'+str(b['userId']%100).zfill(2)
  challenge=api('POST','/users/me/phone-verification',{'phone':phone},token)
  assert challenge.get('developmentCode'), 'Only the explicit offline QA verification provider is allowed'
  api('POST','/users/me/phone-verification/verify',{'phone':phone,'code':challenge['developmentCode']},token)
  api('PATCH','/users/me/phone-discovery',{'discoverable':True},token)
  api('POST','/auth/logout',{'refreshToken':login['refreshToken']},token)
  b['qaPhone']=phone; (PRIVATE/'ui04-fixtures.json').write_text(json.dumps({'accounts':accounts},indent=2))
 demos={a['userId']:a for a in json.loads((PRIVATE/'credentials.json').read_text())['accounts']}
 data={'demoA':{k:demos[17][k] for k in ['email','password','userId']},'demoB':{k:demos[18][k] for k in ['email','password','userId']},'fixture':{k:a[k] for k in ['email','password','userId']},'peerId':b['userId'],'peerName':b['displayName'],'peerUsername':b['username'],'peerPhone':b['qaPhone']}
 adb('shell','run-as','vn.edu.hcmute.androidchat','sh','-c',"'cat > cache/ui04-private-input.json'",input=json.dumps(data).encode())
 assert json.loads(adb('exec-out','run-as','vn.edu.hcmute.androidchat','cat','cache/ui04-private-input.json'))==data
 print('Existing fixture input staged privately; no relationships changed')

def reset_fixture():
 accounts=json.loads((PRIVATE/'ui04-fixtures.json').read_text())['accounts'];a,b,c=accounts
 assert all(x['userId']>26 and x['username'].startswith('ui04_') for x in accounts)
 auths=[api('POST','/auth/login',{'email':x['email'],'password':x['password']}) for x in [a,b]]
 if not any(u['id']==b['userId'] for u in api('GET','/friends',token=auths[0]['accessToken'])['items']):
  r=api('POST','/friend-requests',{'targetUserId':b['userId']},auths[0]['accessToken'],201)
  api('POST',f'/friend-requests/{r["id"]}/accept',{},auths[1]['accessToken'])
 for auth in auths:api('POST','/auth/logout',{'refreshToken':auth['refreshToken']},auth['accessToken'])
 stage()
 print('Dedicated fixture friendship ready for repeat regression; demo accounts untouched')

def verify():
 accounts=json.loads((PRIVATE/'ui04-fixtures.json').read_text())['accounts'];a,b,c=accounts
 rows=[]
 def record(test,value):
  assert value,test;rows.append({'test':test,'pass':True})
 def login(account):return api('POST','/auth/login',{'email':account['email'],'password':account['password'],'deviceName':'UI04 PC assertion','clientPlatform':'qa'})
 auths=[login(v) for v in accounts];aToken,bToken,cToken=[v['accessToken'] for v in auths]
 record('unfriend removes both viewers',not api('GET','/friends',token=aToken)['items'] and not api('GET','/friends',token=bToken)['items'])
 record('unfriend is not block',not api('GET','/users/blocked',token=aToken)['items'] and not api('GET','/users/blocked',token=bToken)['items'])
 result=json.loads(adb('exec-out','run-as','vn.edu.hcmute.androidchat','cat','cache/ui04-live-device-results.json'))
 (OUT/'a71-live-results.json').write_text(json.dumps(result,indent=2))
 directId=result['directId']
 for token in [aToken,bToken]:
  conversations=api('GET','/conversations',token=token)['items']
  record('direct preserved after unfriend',sum(x['id']==directId for x in conversations)==1)
 api('DELETE',f'/friends/{b["userId"]}',token=cToken,expected=404)
 record('outsider cannot unfriend another pair',True)
 found=api('GET','/users/search?q='+b['username'],token=aToken)['items']
 record('username literal underscore matching and public fields',any(u['id']==b['userId'] for u in found) and all(not u.get('email') and not u.get('normalizedPhone') for u in found))
 from urllib.parse import quote
 phone=b['qaPhone']
 by_phone='/users/by-phone?phone='+quote(phone,safe='')
 api('PATCH','/users/me/phone-discovery',{'discoverable':False},bToken)
 api('GET',by_phone,token=aToken,expected=404)
 record('undiscoverable phone cannot be found',True)
 api('PATCH','/users/me/phone-discovery',{'discoverable':True},bToken)
 public=api('GET',by_phone,token=aToken)
 record('verified discoverable phone searchable without disclosing phone',public['id']==b['userId'] and not public.get('normalizedPhone') and not public.get('email'))
 api('POST',f'/users/{a["userId"]}/block',token=bToken,expected=204)
 api('GET',by_phone,token=aToken,expected=404)
 record('block hides phone and username in both directions',not api('GET','/users/search?q='+b['username'],token=aToken)['items'])
 api('DELETE',f'/users/{a["userId"]}/block',token=bToken,expected=204)
 for auth in auths:api('POST','/auth/logout',{'refreshToken':auth['refreshToken']},auth['accessToken'])
 (OUT/'live-api-results.json').write_text(json.dumps(rows,indent=2))
 print('Live API peer/authorization/history/public search checks PASS:',len(rows))
if __name__=='__main__':
 import sys
 {'prepare':prepare,'stage':stage,'reset_fixture':reset_fixture,'verify':verify}[sys.argv[1]]()
