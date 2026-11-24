"""A71 production media repository -> live PostgreSQL QA -> PC WS + download/hash.

No credentials in source/output. Continuation tokens remain in the pre-existing private QA directory.
"""
import os,json,hashlib,subprocess,threading,time,urllib.request,urllib.error
from pathlib import Path
ROOT=Path(__file__).resolve().parent
OUT=ROOT/'evidence'; OUT.mkdir(exist_ok=True)
ns={};src=ROOT.parent.parent/'final_fix/live_qa.py'
exec(compile(src.read_text(encoding='utf-8-sig').split('try:run()')[0],str(src),'exec'),ns)
private=Path(os.environ['LOCALAPPDATA'])/'Temp/android-chat-qa-postgres'
state_path=private/'phase6b-state.json'
state=json.loads(state_path.read_text())
assert state['b']['user']['id']==9 and state['c']['user']['id']==10
BASE='http://127.0.0.1:18080'
def request(path,user=None,body=None):
    headers={}
    if user: headers['Authorization']='Bearer '+user['accessToken']
    data=None
    if body is not None: data=json.dumps(body).encode();headers['Content-Type']='application/json'
    try:
        with urllib.request.urlopen(urllib.request.Request(BASE+path,data,headers),timeout=15) as r:return r.status,r.read()
    except urllib.error.HTTPError as e:return e.code,e.read()
for key in ('b','c'):
    status,data=request('/auth/refresh',body={'refreshToken':state[key]['refreshToken']})
    assert status==200,'QA refresh failed; no token output'
    state[key]=json.loads(data)
    state_path.write_text(json.dumps(state))
assert json.loads(request('/health')[1])['database']=='UP'
ws=ns['WS'](state['b']);ws.s.settimeout(3)
events=[];stop=threading.Event()
def receive():
    while not stop.is_set():
        try:
            event=ws.event('message.created')
            if event.get('content','').startswith('QA8-MEDIA-'):
                events.append(event)
        except (TimeoutError,AssertionError):continue
        except Exception as e:
            events.append({'receiver_error':type(e).__name__});break
thread=threading.Thread(target=receive);thread.start()
adb=str(Path(os.environ['LOCALAPPDATA'])/'Android/Sdk/platform-tools/adb.exe')
try:
    run=subprocess.run([adb,'-s','R58N221253X','shell','am','instrument','-w','-e','class',
        'vn.edu.hcmute.androidchat.qa.Phase8MediaDeviceTest',
        'vn.edu.hcmute.androidchat.test/androidx.test.runner.AndroidJUnitRunner'],
        capture_output=True,encoding='utf-8',errors='replace',timeout=150)
    output=run.stdout+run.stderr
    (OUT/'device-instrumentation.txt').write_text(output,encoding='utf-8')
    print(output,flush=True)
    records=[json.loads(line.split('phase8_media=',1)[1]) for line in output.splitlines() if 'INSTRUMENTATION_STATUS: phase8_media=' in line]
    deadline=time.time()+10
    while len(events)<len(records) and time.time()<deadline:time.sleep(.1)
finally:
    stop.set();thread.join(5);ws.close()
(OUT/'pc-ws-events.json').write_text(json.dumps(events,indent=2),encoding='utf-8')
results=[]
for rec in records:
    mid=rec['mediaId']; message=rec['messageId']
    matching=[e for e in events if e.get('mediaRef')==mid and e.get('id')==message]
    status,data=request(f'/media/{mid}/download',state['b'])
    metadata_status,metadata=request(f'/media/{mid}',state['b'])
    denied,_=request(f'/media/{mid}/download',state['c'])
    anon,_=request(f'/media/{mid}/download')
    rec.update(pcMessageReceived=bool(matching),pcDownloadStatus=status,
        pcSha256=hashlib.sha256(data).hexdigest(),pcMetadataStatus=metadata_status,
        outsiderDownloadStatus=denied,unauthenticatedDownloadStatus=anon)
    rec['pass']=bool(matching) and status==200 and rec['pcSha256']==rec['sha256'] and denied==404 and anon==401
    if metadata_status==200:rec['pcMetadata']=json.loads(metadata)
    results.append(rec)
(OUT/'media-results.json').write_text(json.dumps(results,indent=2),encoding='utf-8')
print('DEVICE RECORDS',len(records),'PC/ACL PASS',sum(r['pass'] for r in results),flush=True)
if 'OK (1 test)' not in output or len(results)!=4 or not all(r['pass'] for r in results):raise SystemExit(1)
