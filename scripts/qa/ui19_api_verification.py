"""Read/reauth QA verification. Never alters profiles, privacy, friendships or group state."""
import hashlib,json,os,subprocess,urllib.request,urllib.error
from pathlib import Path
BASE='http://127.0.0.1:18080'
private=Path(os.environ['LOCALAPPDATA'])/'AndroidChatQA/runtime'
def api(method,path,body=None,token=None):
    h={'Content-Type':'application/json'}
    if token:h['Authorization']='Bearer '+token
    try:
        with urllib.request.urlopen(urllib.request.Request(BASE+path,json.dumps(body).encode() if body is not None else None,h,method=method),timeout=20) as r:
            data=r.read();return r.status,json.loads(data) if 'application/json' in r.headers.get('Content-Type','') else data
    except urllib.error.HTTPError as e:return e.code,None
def main():
    accounts=json.loads((private/'ui17-accounts.json').read_text());assert [a['userId'] for a in accounts]==[138,139,140]
    evidence=json.loads(Path('docs/qa/ui19_direct_chat_info/fixture_evidence.json').read_text())
    sessions=[];results=[]
    try:
        for a in accounts:
            code,s=api('POST','/auth/login',{k:a[k] for k in ('email','password')});assert code==200;sessions.append(s)
        owner,peer,outsider=[s['accessToken'] for s in sessions]
        profile=api('GET','/users/me',token=peer)[1]
        def session_count():
            sql='SELECT count(*) FROM sessions WHERE user_id IN (138,139,140);'
            out=subprocess.run(['docker','--context','desktop-linux','exec','android-chat-qa-postgres','psql','-U','postgres','-d','android_chat_qa','-Atc',sql],capture_output=True,text=True,check=True)
            return int(out.stdout.strip())
        before=session_count()
        assert api('POST','/auth/verify-password',{'password':'wrong'})[0]==401
        assert api('POST','/auth/verify-password',{'password':accounts[0]['password']},peer)==(200,{'verified':False})
        assert api('POST','/auth/verify-password',{'password':accounts[1]['password']},peer)==(200,{'verified':True})
        assert before==session_count();assert profile==api('GET','/users/me',token=peer)[1]
        results.append({'test':'PostgreSQL password verification: JWT owner, wrong/correct, no new sessions/profile change','result':'PASS'})
        for f in evidence['fixtures']:
            code,data=api('GET',f"/media/{f['mediaId']}/download",token=peer)
            assert code==200 and hashlib.sha256(data).hexdigest()==f['sha256']
            assert api('GET',f"/media/{f['mediaId']}/download",token=outsider)[0] in (403,404)
            assert api('GET',f"/media/{f['mediaId']}/download")[0]==401
            results.append({'test':f['name']+' recipient integrity + outsider/unauth denial','result':'PASS'})
        code,messages=api('GET',f"/conversations/{evidence['directId']}/messages",token=peer)
        assert code==200
        for f in evidence['fixtures']:assert any(m.get('mediaRef')==f['mediaId'] for m in messages['items'])
        results.append({'test':'PC recipient sees actual media messages/metadata','result':'PASS'})
        assert api('GET','/health')[1]['database']=='UP'
        Path('docs/qa/ui19_direct_chat_info/live_api_verification.json').write_text(json.dumps({'results':results,'qaDatabase':'android_chat_qa:55484','noProfileChanges':True},indent=2))
        print('UI19 live QA API/security/media checks PASS; no credentials logged.')
    finally:
        for s in sessions:api('POST','/auth/logout',{'refreshToken':s['refreshToken']},s['accessToken'])
if __name__=='__main__':main()
