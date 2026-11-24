import json,subprocess,urllib.request
from pathlib import Path
base='http://127.0.0.1:18080'
def api(method,path,body=None,token=None):
 req=urllib.request.Request(base+path,data=json.dumps(body).encode() if body is not None else None,method=method,headers={'Content-Type':'application/json',**({'Authorization':'Bearer '+token} if token else {})})
 with urllib.request.urlopen(req,timeout=12) as r:return json.load(r)
accounts=json.loads(Path('C:/Users/huy/AppData/Local/AndroidChatQA/manual-demo-accounts/credentials.json').read_text(encoding='utf-8'))['accounts']
for account in accounts:
 login=api('POST','/auth/login',{'email':account['email'],'password':account['password']})
 try:
  items=api('GET','/conversations',token=login['accessToken'])['items']
  groups=[x for x in items if x['type']=='GROUP']
  directs=[x for x in items if x['type']=='DIRECT' and x.get('peerUserId') in range(17,27)]
  if not groups or not directs:continue
  group=groups[0];direct=directs[0]
  payload=json.dumps({'userId':account['userId'],'email':account['email'],'password':account['password'],'groupId':group['id'],'groupTitle':group['name'],'directId':direct['id'],'directTitle':direct['name']}).encode()
  adb=['C:/Users/huy/AppData/Local/Android/Sdk/platform-tools/adb.exe','-s','R58N221253X']
  r=subprocess.run(adb+['shell','run-as','vn.edu.hcmute.androidchat','sh','-c',"'cat > cache/ui16-private-input.json'"],input=payload,capture_output=True);assert r.returncode==0
  print('Existing QA group/direct selected and credentials staged only in app-private cache; no conversation/group mutation')
  break
 finally:api('POST','/auth/logout',{'refreshToken':login['refreshToken']},login['accessToken'])
else:raise RuntimeError('No existing QA demo group plus direct available; no group will be created')
