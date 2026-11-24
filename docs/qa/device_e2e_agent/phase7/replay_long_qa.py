"""Explicit QA-only device instrumentation + PC recipient integrity check."""
import os,json,hashlib,subprocess,threading,re,urllib.request
from pathlib import Path
ROOT=Path(__file__).resolve().parent
n={};src=ROOT.parent.parent/"final_fix/live_qa.py"
exec(compile(src.read_text(encoding="utf-8-sig").split("try:run()")[0],str(src),"exec"),n)
state_path=Path(os.environ["LOCALAPPDATA"])/"Temp/android-chat-qa-postgres/phase6b-state.json"
s=json.loads(state_path.read_text())
assert s["b"]["user"]["username"].startswith("peer"), "Only the synthetic QA peer is allowed"
s["b"]=json.load(urllib.request.urlopen(urllib.request.Request(
 "http://127.0.0.1:18080/auth/refresh",json.dumps({"refreshToken":s["b"]["refreshToken"]}).encode(),
 {"Content-Type":"application/json"})))
state_path.write_text(json.dumps(s))
w=n["WS"](s["b"]);w.s.settimeout(60);result={}
def receive():
 try:
  for i in range(100):
   try:e=w.event("message.created")
   except AssertionError:continue
   content=e.get("content","")
   if re.match(r"^QA7-LONG-\d+-",content):
    result.update(received=True,length=len(content),sha256=hashlib.sha256(content.encode()).hexdigest(),matches_expected=bool(re.fullmatch(r"QA7-LONG-\d+-"+("0123456789abcdef"*128),content)));break
 except Exception as e:result["error_type"]=type(e).__name__
t=threading.Thread(target=receive);t.start()
adb=str(Path(os.environ["LOCALAPPDATA"])/"Android/Sdk/platform-tools/adb.exe")
r=subprocess.run([adb,"shell","am","instrument","-w","-e","class","vn.edu.hcmute.androidchat.Phase7LongMessageDeviceTest","vn.edu.hcmute.androidchat.test/androidx.test.runner.AndroidJUnitRunner"],capture_output=True,text=True,encoding="utf-8",errors="replace",timeout=90)
(ROOT/"evidence/long-instrumentation.txt").write_text(r.stdout+r.stderr,encoding="utf-8")
print(r.stdout,flush=True);t.join(65);w.close()
(ROOT/"evidence/long-message-pc.json").write_text(json.dumps(result,indent=2),encoding="utf-8");print(result,flush=True)
if "OK (1 test)" not in r.stdout or not result.get("matches_expected"):raise SystemExit(1)
