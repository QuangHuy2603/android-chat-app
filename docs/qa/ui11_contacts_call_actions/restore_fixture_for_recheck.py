"""Restore only the three explicit UI11 synthetic fixture relationships for a repeat check."""
import json,urllib.request,urllib.error
from pathlib import Path
r=Path(__file__).resolve().parent
private=Path.home()/"AppData/Local/AndroidChatQA/manual-demo-accounts/ui11-fixtures.json"
accounts=json.loads(private.read_text())["accounts"]
assert len(accounts)==3 and all(a["userId"]>26 and a["username"].startswith("ui11_") for a in accounts)
def api(method,path,body=None,user=None):
 h={"Content-Type":"application/json"}
 if user:h["Authorization"]="Bearer "+user["accessToken"]
 req=urllib.request.Request("http://127.0.0.1:18080"+path,data=json.dumps(body).encode() if body is not None else None,headers=h,method=method)
 with urllib.request.urlopen(req,timeout=15) as res:return json.loads(res.read() or b"null")
sessions=[]
try:
 for a in accounts:sessions.append(api("POST","/auth/login",{"email":a["email"],"password":a["password"]}))
 friends=api("GET","/friends",user=sessions[0])["items"]
 blocked=api("GET","/users/blocked",user=sessions[0])["items"]
 expected=json.loads((r/"device-results.json").read_text())
 assert expected["unfriendedPeer"] not in {x["id"] for x in friends}
 assert expected["blockedPeer"] in {x["id"] for x in blocked}
 (r/"initial-fixture-mutations-verified.json").write_text(json.dumps({"unfriendPersisted":True,"blockPersisted":True,"fixtureUserId":accounts[0]["userId"]},indent=2))
 for i in [1,2]:
  peer=accounts[i]["userId"]
  if peer in {x["id"] for x in blocked}:api("DELETE",f"/users/{peer}/block",user=sessions[0])
  friends=api("GET","/friends",user=sessions[0])["items"]
  if peer not in {x["id"] for x in friends}:
   req=api("POST","/friend-requests",{"targetUserId":peer},sessions[0]);api("POST",f'/friend-requests/{req["id"]}/accept',{},sessions[i])
 print("Only UI11 fixture relationships restored after verifying persisted mutations; demo data untouched")
finally:
 for u in sessions:api("POST","/auth/logout",{"refreshToken":u["refreshToken"]},u)
