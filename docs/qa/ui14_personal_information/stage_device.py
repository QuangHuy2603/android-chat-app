import json,secrets,uuid,subprocess,urllib.request
key='ui14device'+uuid.uuid4().hex[:10];password=secrets.token_urlsafe(20)
req=urllib.request.Request('http://127.0.0.1:18080/auth/register',data=json.dumps({'email':key+'@example.invalid','username':key,'password':password,'displayName':'UI14 Device QA'}).encode(),headers={'Content-Type':'application/json'})
with urllib.request.urlopen(req) as r: data=json.load(r)
payload=json.dumps({'userId':data['user']['id'],'email':key+'@example.invalid','password':password}).encode()
r=subprocess.run(['C:/Users/huy/AppData/Local/Android/Sdk/platform-tools/adb.exe','-s','R58N221253X','shell','run-as','vn.edu.hcmute.androidchat','sh','-c',"'cat > cache/ui14-private-input.json'"],input=payload,capture_output=True)
assert r.returncode==0
print('Synthetic UI14 fixture staged in private cache')
