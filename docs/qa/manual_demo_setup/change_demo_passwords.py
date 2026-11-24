"""Guarded Phase 9B orchestration; no plaintext secrets in source, CLI args or reports."""
import json,os,subprocess,urllib.request,urllib.error,datetime,sys
from pathlib import Path
ROOT=Path(__file__).resolve().parent
PRIVATE=Path(os.environ['LOCALAPPDATA'])/'AndroidChatQA/manual-demo-accounts'
CREDS=PRIVATE/'credentials.json'
BASE='http://127.0.0.1:18080'
def sql(query):
    r=subprocess.run(['docker','exec','android-chat-qa-postgres','psql','-U','postgres','-d','android_chat_qa','-At','-v','ON_ERROR_STOP=1','-c',query],capture_output=True,encoding='utf-8',check=True)
    return json.loads(r.stdout)
def api(path,body=None,token=None):
    headers={'Content-Type':'application/json'}
    if token:headers['Authorization']='Bearer '+token
    try:
        with urllib.request.urlopen(urllib.request.Request(BASE+path,json.dumps(body).encode() if body is not None else None,headers),timeout=30) as r:
            return r.status,json.load(r)
    except urllib.error.HTTPError as e:return e.code,{}
def login(email,password):return api('/auth/login',{'email':email,'password':password,'deviceName':'Phase9B password verification','clientPlatform':'qa-pc'})
def logout(auth):
    status,data=api('/auth/logout',{'refreshToken':auth['refreshToken']},auth['accessToken'])
    assert status==200 and data.get('revoked') is True
def snapshot():
    tables=sql("SELECT coalesce(json_agg(table_name ORDER BY table_name),'[]'::json) FROM information_schema.tables WHERE table_schema='public';")
    result={}
    for table in tables:
        assert table.replace('_','').isalnum()
        if table=='sessions':continue # Login verification legitimately creates/revokes auth sessions.
        expression="to_jsonb(t) - 'password_hash'" if table=='users' else 'to_jsonb(t)'
        result[table]=sql(f"SELECT json_build_object('count',count(*),'digest',md5(coalesce(string_agg(v::text,E'\\n' ORDER BY v::text),''))) FROM (SELECT {expression} AS v FROM {table} t) s;")
    return result
def save_private(path,data):
    tmp=path.with_suffix('.pendingwrite');tmp.write_text(json.dumps(data,ensure_ascii=False,indent=2),encoding='utf-8');os.replace(tmp,path)
def main():
    new_password=sys.stdin.readline().rstrip('\r\n')
    assert 10<=len(new_password.encode())<=72,'Must satisfy unchanged existing password policy'
    document=json.loads(CREDS.read_text());accounts=document['accounts']
    assert len(accounts)==10 and {a['userId'] for a in accounts}==set(range(17,27))
    for i,a in enumerate(sorted(accounts,key=lambda x:x['userId']),1):
        assert a['username']==f'demo{i:02d}' and a['email']==f'demo{i:02d}@example.invalid'
        assert a['password']!=new_password,'Already changed; stop before mutation and inspect state'
    status,health=api('/health');assert status==200 and health['status']==health['database']=='UP'
    assert sql('SELECT to_json(current_database());')=='android_chat_qa'
    ports=json.loads(subprocess.check_output(['docker','inspect','android-chat-qa-postgres','--format','{{json .NetworkSettings.Ports}}'],encoding='utf-8'))
    assert ports['5432/tcp']==[{'HostIp':'127.0.0.1','HostPort':'55484'}]
    before=snapshot()
    old={a['username']:a['password'] for a in accounts}
    # Verify saved old credentials are valid before reset; no blind overwrite.
    for a in accounts:
        status,auth=login(a['email'],a['password']);assert status==200
        assert auth['user']['id']==a['userId']
        logout(auth)
    journal=PRIVATE/'password-change-pending.json'
    assert not journal.exists(),'Unresolved private recovery journal exists; inspect before proceeding'
    save_private(journal,{'phase':'9B','status':'PREPARED','newPassword':new_password,'previousCredentials':document})
    backend=ROOT.parents[2]/'backend'
    # Compute from workspace root, not arbitrary caller cwd.
    workspace=ROOT.parents[2]
    backend=workspace/'backend'
    run=subprocess.run(['java','--class-path',str(backend/'build/install/android-chat-backend/lib/*'),str(ROOT/'QaDemoPasswordReset.java')],input=new_password+'\n',capture_output=True,encoding='utf-8',timeout=90)
    assert run.returncode==0 and 'QA_PASSWORD_RESET_COMMITTED count=10' in run.stdout,'QA reset tool failed; private journal retained'
    results=[]
    for a in accounts:
        status,auth=login(a['email'],new_password);assert status==200,'New login failed; journal retained'
        try:
            assert auth['user']['id']==a['userId'] and auth['user']['username']==a['username'] and auth['user']['displayName']==a['displayName']
            me_status,me=api('/users/me',token=auth['accessToken']);assert me_status==200 and me['id']==a['userId']
        finally:logout(auth)
        old_status,unexpected=login(a['email'],old[a['username']])
        if old_status==200:logout(unexpected)
        assert old_status==401,'Old password must be rejected'
        a.update(password=new_password,loginVerification='PASS',oldPasswordRejected=True,
                 passwordChangedAt=datetime.datetime.now(datetime.timezone.utc).isoformat())
        results.append({'username':a['username'],'email':a['email'],'userId':a['userId'],'newLoginStatus':status,'oldLoginStatus':old_status,'profileVerified':True})
        print(a['username'],'NEW_LOGIN_PASS','OLD_PASSWORD_REJECTED',flush=True)
    after=snapshot();assert before==after,'Non-password data changed; inspect before handoff'
    save_private(CREDS,document)
    encoded=sql("SELECT json_build_object('count',count(*),'uniqueHashes',count(DISTINCT password_hash),'cost12',bool_and(left(password_hash,7)='$2a$12$')) FROM users WHERE id BETWEEN 17 AND 26;")
    assert encoded=={'count':10,'uniqueHashes':10,'cost12':True}
    status,health=api('/health');assert status==200 and health['status']==health['database']=='UP'
    report={'phase':'9B','changed':10,'newLoginPass':10,'oldPasswordRejected':10,'accounts':results,
            'nonPasswordDataUnchanged':before==after,'beforeSnapshots':before,'afterSnapshots':after,
            'encoder':encoded,'health':health,'credentialsPath':str(CREDS),'productionPolicyChanged':False,
            'existingSessionsModified':False,'verificationSessions':'Created only by true login and logged out',
            'completedAt':datetime.datetime.now(datetime.timezone.utc).isoformat()}
    (ROOT/'password-change-verification.json').write_text(json.dumps(report,indent=2),encoding='utf-8')
    journal.unlink() # Only after complete API verification + atomic credentials update + report persistence.
    print('PHASE9B_PASS changed=10 newLogin=10 oldRejected=10 nonPasswordDataUnchanged=true')
if __name__=='__main__':
    try:main()
    except Exception as e:
        print('PHASE9B_STOPPED',type(e).__name__,'No secret dump; inspect private journal/state before retry.')
        raise SystemExit(1)
