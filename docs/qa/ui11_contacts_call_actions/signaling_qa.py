"""PC-only synthetic signaling; no WebRTC/media/device control."""
import json,secrets,time,urllib.request,urllib.error,uuid,subprocess
from pathlib import Path
ROOT=Path(__file__).resolve().parent
ns={};src=ROOT.parent/"final_fix/live_qa.py"
exec(compile(src.read_text(encoding="utf-8-sig").split("try:run()")[0],str(src),"exec"),ns)
WS=ns["WS"]
def api(method,path,body=None,user=None):
 h={"Content-Type":"application/json"}
 if user:h["Authorization"]="Bearer "+user["accessToken"]
 req=urllib.request.Request("http://127.0.0.1:18080"+path,data=None if body is None else json.dumps(body).encode(),headers=h,method=method)
 try:
  with urllib.request.urlopen(req,timeout=15) as r:return r.status,json.loads(r.read() or b"null")
 except urllib.error.HTTPError as e:return e.code,json.loads(e.read() or b"null")
private=Path.home()/"AppData/Local/AndroidChatQA/manual-demo-accounts/ui11-signaling-fixtures.json"
if not private.exists():
 accounts=[];stamp=str(int(time.time()))
 for i in range(3):
  a={"email":f"ui11sig_{stamp}_{i}@example.invalid","username":f"ui11sig_{stamp}_{i}","displayName":f"UI11 Signal {i}","password":secrets.token_urlsafe(24)}
  code,u=api("POST","/auth/register",a);assert code==201
  a["userId"]=u["user"]["id"];assert a["userId"]>26;accounts.append(a)
  api("POST","/auth/logout",{"refreshToken":u["refreshToken"]},u)
 private.write_text(json.dumps(accounts))
accounts=json.loads(private.read_text());users=[];sockets=[];out={}
try:
 for a in accounts:
  code,u=api("POST","/auth/login",{"email":a["email"],"password":a["password"],"deviceName":"UI11 PC signaling only"});assert code==200
  users.append(u)
 a,b,c=users;aid=a["user"]["id"];bid=b["user"]["id"]
 code,direct=api("POST","/conversations/direct",{"targetUserId":bid},a);assert code==200;cid=direct["id"]
 wa,wb,wc=[WS(u) for u in users];sockets=[wa,wb,wc]
 for w in sockets:w.event("presence")
 callid="ui11-signal-"+str(uuid.uuid4())
 def send(w,kind,target,media=None,conv=cid):
  w.send("call.signal",{"conversationId":conv,"callId":callid,"signalType":kind,"targetUserId":target,"sdpOrCandidate":media})
 for media in ["AUDIO","VIDEO"]:
  send(wa,"INVITE",bid,media);e=wb.event("call.signal");assert e["fromUserId"]==aid and e["sdpOrCandidate"]==media and e["targetUserId"]==bid
  send(wb,"ACCEPT",aid);assert wa.event("call.signal")["signalType"]=="ACCEPT"
  send(wa,"END",bid);assert wb.event("call.signal")["signalType"]=="END"
  out[media+"_INVITE_ACCEPT_END"]="PASS"
 send(wa,"INVITE",aid,"AUDIO");assert wa.event("error")["code"]=="FORBIDDEN";out["SELF_DENIED"]="PASS"
 send(wa,"INVITE",bid,"AUDIO",99999999);assert wa.event("error")["code"]=="FORBIDDEN";out["MISSING_CONVERSATION_DENIED"]="PASS"
 send(wc,"INVITE",bid,"AUDIO");assert wc.event("error")["code"]=="FORBIDDEN";out["OUTSIDER_DENIED"]="PASS"
 code,_=api("POST",f"/users/{bid}/block",{},a);assert code==204
 send(wa,"INVITE",bid,"AUDIO");assert wa.event("error")["code"]=="BLOCKED";out["BLOCKED_DENIED"]="PASS"
 code,_=api("POST","/calls/invite",{"calleeId":bid,"conversationId":cid,"media":"audio"},a);assert code==403;out["REST_BLOCKED_DENIED"]="PASS"
 code,_=api("DELETE",f"/users/{bid}/block",user=a);assert code==204
 send(wa,"INVITE",bid,"VIDEO");assert wb.event("call.signal")["sdpOrCandidate"]=="VIDEO";out["UNBLOCK_SIGNALING"]="PASS"
 send(wa,"END",bid);assert wb.event("call.signal")["signalType"]=="END"
 code,_=api("POST","/auth/logout",{"refreshToken":a["refreshToken"]},a);assert code==200
 rejected=False
 try: bad=WS(a);bad.close()
 except AssertionError:rejected=True
 assert rejected;out["REVOKED_SESSION_DENIED"]="PASS"
 out.update(fixtureUserIds=[u["user"]["id"] for u in users],conversationId=cid,mediaStarted=False,deviceUsed=False,status="CALL_SIGNALING_PASS")
 (ROOT/"live-signaling-results.json").write_text(json.dumps(out,indent=2))
 print("PC-only real QA signaling: "+str(len([v for v in out.values() if v=="PASS"]))+" checks PASS; no WebRTC/media/device used")
finally:
 for w in sockets:
  try:w.close()
  except Exception:pass
 for u in users:
  try:api("POST","/auth/logout",{"refreshToken":u["refreshToken"]},u)
  except Exception:pass
