"""QA fixture setup/collection; no secrets in output/repository."""
import json,subprocess,secrets,time,urllib.request,sys,hashlib
from pathlib import Path
ROOT=Path(__file__).resolve().parent
PRIVATE=Path.home()/"AppData/Local/AndroidChatQA/manual-demo-accounts/ui10-fixtures.json"
ADB=str(Path.home()/"AppData/Local/Android/Sdk/platform-tools/adb.exe")
def adb(*args,input=None):
 p=subprocess.run([ADB,"-s","R58N221253X",*args],input=input,capture_output=True,check=True,timeout=40);return p.stdout
def api(method,path,body=None,auth=None):
 h={"Content-Type":"application/json"}
 if auth:h["Authorization"]="Bearer "+auth["accessToken"]
 req=urllib.request.Request("http://127.0.0.1:18080"+path,data=json.dumps(body).encode() if body is not None else None,headers=h,method=method)
 with urllib.request.urlopen(req,timeout=20) as res:return json.load(res)
def demo_snapshot():
 sql=(ROOT.parent/"ui05_auth_header/qa_snapshot.sql").read_text()
 result=subprocess.run(["docker","exec","android-chat-qa-postgres","psql","-U","postgres","-d","android_chat_qa","-At","-v","ON_ERROR_STOP=1","-c",sql],capture_output=True,check=True)
 return json.loads(result.stdout)
if sys.argv[1]=="stage":
 (ROOT/"demo-before.json").write_text(json.dumps(demo_snapshot(),indent=2))
 if not PRIVATE.exists():
  stamp=str(int(time.time()));accounts=[];sessions=[]
  for i in range(3):
   account={"email":f"ui10_{stamp}_{i}@example.invalid","username":f"ui10_{stamp}_{i}","displayName":f"UI10 QA Peer {i}","password":secrets.token_urlsafe(24)}
   auth=api("POST","/auth/register",account);account["userId"]=auth["user"]["id"];assert account["userId"]>26
   accounts.append(account);sessions.append(auth)
  for peer in [1,2]:
   req=api("POST","/friend-requests",{"targetUserId":accounts[peer]["userId"]},sessions[0])
   api("POST",f'/friend-requests/{req["id"]}/accept',{},sessions[peer])
  for auth in sessions:api("POST","/auth/logout",{"refreshToken":auth["refreshToken"]},auth)
  PRIVATE.write_text(json.dumps({"accounts":accounts},indent=2))
 data=json.loads(PRIVATE.read_text());assert all(x["userId"]>26 and x["username"].startswith("ui10_") for x in data["accounts"])
 data["groupName"]="UI10 QA commit "+str(int(time.time()))
 adb("shell","run-as","vn.edu.hcmute.androidchat","sh","-c","'cat > cache/ui10-private-input.json'",input=json.dumps(data).encode())
 print("Three synthetic QA fixture accounts ready; IDs outside demo17-26; private input staged")
elif sys.argv[1]=="collect":
 (ROOT/"screenshots").mkdir(exist_ok=True)
 for name in ["avatar_preview_before_save","avatar_after_cancel","avatar_after_save","group_draft_before_cancel","group_form_after_reopen","topbar_light_white_foreground","topbar_dark_unchanged"]:
  data=adb("exec-out","run-as","vn.edu.hcmute.androidchat","cat","cache/ui10_"+name+".png");assert data.startswith(b"\x89PNG")
  (ROOT/"screenshots"/(name+".png")).write_bytes(data)
 data=adb("exec-out","run-as","vn.edu.hcmute.androidchat","cat","cache/ui10-results.json");(ROOT/"device-results.json").write_bytes(data)
 after=demo_snapshot();assert after==json.loads((ROOT/"demo-before.json").read_text())
 (ROOT/"demo-after.json").write_text(json.dumps({"unchanged":True,"digests":after},indent=2))
 print("Collected seven A71 screenshots; demo profiles/relations/messages unchanged")
