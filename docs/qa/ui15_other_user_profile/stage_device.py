import json,secrets,uuid,subprocess,urllib.request
base='http://127.0.0.1:18080'
def api(method,path,body=None,token=None):
 req=urllib.request.Request(base+path,data=json.dumps(body).encode() if body is not None else None,method=method,headers={'Content-Type':'application/json',**({'Authorization':'Bearer '+token} if token else {})})
 with urllib.request.urlopen(req,timeout=15) as r:return json.load(r)
accounts=[]
for role in ['Viewer','Peer']:
 key='ui15'+uuid.uuid4().hex[:12];password=secrets.token_urlsafe(20)
 data=api('POST','/auth/register',{'email':key+'@example.invalid','username':key,'password':password,'displayName':'UI15 QA '+role})
 accounts.append((data,key+'@example.invalid',password))
viewer,peer=[x[0] for x in accounts]
api('PATCH','/users/me',{'bio':'UI15 QA peer bio'},peer['accessToken'])
fields={k:{'value':v,'visibility':visibility} for k,v,visibility in [('livingPlace','UI15 PUBLIC city','PUBLIC'),('hometown','UI15 FRIEND hometown','FRIENDS'),('birthDate','2000-01-02','ONLY_ME'),('occupation','UI15 PUBLIC role','PUBLIC'),('workplace','UI15 FRIEND organization','FRIENDS'),('gender','OTHER','ONLY_ME'),('relationshipStatus','SINGLE','ONLY_ME')]}
api('PATCH','/users/me/personal-information',fields,peer['accessToken'])
fr=api('POST','/friend-requests',{'targetUserId':peer['user']['id']},viewer['accessToken'])
api('POST','/friend-requests/'+fr['id']+'/accept',{},peer['accessToken'])
conv=api('POST','/conversations/direct',{'targetUserId':peer['user']['id']},viewer['accessToken'])
payload=json.dumps({'userId':viewer['user']['id'],'email':accounts[0][1],'password':accounts[0][2],'peerUserId':peer['user']['id'],'conversationId':conv['id']}).encode()
r=subprocess.run(['C:/Users/huy/AppData/Local/Android/Sdk/platform-tools/adb.exe','-s','R58N221253X','shell','run-as','vn.edu.hcmute.androidchat','sh','-c',"'cat > cache/ui15-private-input.json'"],input=payload,capture_output=True);assert r.returncode==0
print('Synthetic viewer/peer direct-chat fixture staged privately; no demo relationships changed')
