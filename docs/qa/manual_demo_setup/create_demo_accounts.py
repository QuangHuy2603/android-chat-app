"""Only fixed demo01..demo10 on localhost QA; secrets remain in ACL-protected local storage.

No direct database writes, password resets, friend/conversation/message/media creation.
"""
import json,os,secrets,subprocess,urllib.request,urllib.error,datetime
from pathlib import Path
OUT=Path(__file__).resolve().parent
PRIVATE=Path(os.environ['LOCALAPPDATA'])/'AndroidChatQA/manual-demo-accounts'
CREDS=PRIVATE/'credentials.json'
BASE='http://127.0.0.1:18080'
def sql(query):
    p=subprocess.run(['docker','exec','android-chat-qa-postgres','psql','-U','postgres','-d','android_chat_qa','-At','-v','ON_ERROR_STOP=1','-c',query],capture_output=True,encoding='utf-8',check=True)
    return json.loads(p.stdout)
def api(method,path,body=None,token=None):
    headers={'Content-Type':'application/json'}
    if token:headers['Authorization']='Bearer '+token
    try:
        with urllib.request.urlopen(urllib.request.Request(BASE+path,json.dumps(body).encode() if body is not None else None,headers,method=method),timeout=30) as r:
            status=r.status;data=r.read()
    except urllib.error.HTTPError as e:status=e.code;data=e.read()
    # Never include response/request content in raised errors or output.
    if not data:return status,{}
    try:return status,json.loads(data)
    except ValueError:raise RuntimeError('Unexpected non-JSON QA response') from None
def save(document):
    tmp=CREDS.with_suffix('.pending')
    tmp.write_text(json.dumps(document,ensure_ascii=False,indent=2),encoding='utf-8')
    os.replace(tmp,CREDS)
def logout(auth):
    status,result=api('POST','/auth/logout',{'refreshToken':auth['refreshToken']},auth['accessToken'])
    assert status==200 and result.get('revoked') is True,'QA verification session logout failed'
def clean_counts():
    tables=['friend_requests','friend_relationships','user_blocks','conversations','conversation_members','messages','media_objects','call_sessions']
    return {t:sql(f'SELECT count(*) FROM {t};') for t in tables}
def main():
    assert PRIVATE.is_dir(),'Create current-user-only ACL directory before running'
    health_status,health=api('GET','/health')
    assert health_status==200 and health['status']=='UP' and health['database']=='UP'
    network=json.loads((OUT/'preflight-network.json').read_text(encoding='utf-8-sig'))
    assert network['ProcessName']=='java' and network['PostgresConnections'], 'QA backend port bridge not verified'
    bindings=json.loads(subprocess.check_output(['docker','inspect','android-chat-qa-postgres','--format','{{json .NetworkSettings.Ports}}'],encoding='utf-8'))
    assert bindings['5432/tcp']==[{'HostIp':'127.0.0.1','HostPort':'55484'}]
    assert sql('SELECT to_json(current_database());')=='android_chat_qa'
    before=clean_counts()
    fields='id,username,email,display_name,status,normalized_phone,phone_discoverable,phone_verified_at'
    condition="username ~ '^demo(0[1-9]|10)$' OR email ~ '^demo(0[1-9]|10)@example[.]invalid$'"
    existing=sql(f"SELECT coalesce(json_agg(x),'[]'::json) FROM (SELECT {fields} FROM users WHERE {condition}) x;")
    document=json.loads(CREDS.read_text()) if CREDS.exists() else {'backend':BASE,'database':'android_chat_qa','accounts':[]}
    by_name={a['username']:a for a in document['accounts']}
    for row in existing:
        known=by_name.get(row['username'])
        if not known or known.get('email')!=row['email'] or not known.get('password'):
            (OUT/'conflicts.json').write_text(json.dumps({'status':'CONFLICT','users':existing},indent=2))
            raise RuntimeError('CONFLICT: existing account without matching saved credentials; no reset performed')
    for i in range(1,11):
        name=f'demo{i:02d}'
        if name not in by_name:
            chars=[secrets.choice(s) for s in ['abcdefghjkmnpqrstuvwxyz','ABCDEFGHJKMNPQRSTUVWXYZ','23456789','!@#']]
            chars.extend(secrets.choice('abcdefghjkmnpqrstuvwxyzABCDEFGHJKMNPQRSTUVWXYZ23456789') for _ in range(20))
            secrets.SystemRandom().shuffle(chars)
            item={'username':name,'email':name+'@example.invalid','displayName':f'Demo User {i:02d}',
                  'password':''.join(chars),'creationStatus':'PENDING','loginVerification':'NOT_RUN'}
            document['accounts'].append(item);by_name[name]=item
    assert len(document['accounts'])==10 and len({x['password'] for x in document['accounts']})==10
    save(document) # Persist before sending any registration request, including ambiguous network failures.
    results=[]
    for item in document['accounts']:
        was_existing=any(r['username']==item['username'] for r in existing)
        if not was_existing:
            status,auth=api('POST','/auth/register',{k:item[k] for k in ['username','email','displayName','password']} |
                {'deviceName':'Phase9A registration verification','clientPlatform':'qa-pc'})
            if status!=201:
                item['creationStatus']='CONFLICT' if status==409 else f'HTTP_{status}';save(document)
                raise RuntimeError(f"Registration stopped: {item['username']} HTTP {status}; no reset/retry overwrite")
            assert auth['user']['username']==item['username'] and auth['user']['displayName']==item['displayName']
            item.update(userId=auth['user']['id'],creationStatus='CREATED');save(document)
            logout(auth)
        status,auth=api('POST','/auth/login',{'email':item['email'],'password':item['password'],
            'deviceName':'Phase9A login verification','clientPlatform':'qa-pc'})
        if status!=200:
            item['loginVerification']='FAIL';save(document)
            raise RuntimeError(f"Login failed: {item['username']} HTTP {status}; no password reset")
        try:
            user=auth['user'];me_status,me=api('GET','/users/me',token=auth['accessToken'])
            assert me_status==200 and user['id']==me['id']
            assert me['username']==item['username'] and me['email']==item['email'] and me['displayName']==item['displayName']
            conv_status,convs=api('GET','/conversations',token=auth['accessToken'])
            assert conv_status==200 and convs['items']==[], 'Demo account must start without conversations'
            item.update(userId=user['id'],loginVerification='PASS',verifiedAt=datetime.datetime.now(datetime.timezone.utc).isoformat())
            save(document)
            results.append({k:item[k] for k in ['username','email','displayName','userId','creationStatus','loginVerification','verifiedAt']})
            print(item['username'], 'AUTH_LOGIN_PASS', 'userId='+str(user['id']),flush=True)
        finally:logout(auth)
    rows=sql(f"SELECT coalesce(json_agg(x),'[]'::json) FROM (SELECT {fields},(length(password_hash)=60 AND left(password_hash,4)='$2a$') AS bcrypt_hash_present FROM users WHERE {condition} ORDER BY username) x;")
    assert len(rows)==10 and len({r['id'] for r in rows})==10 and len({r['email'] for r in rows})==10
    for r in rows:
        a=by_name[r['username']]
        assert r['id']==a['userId'] and r['email']==a['email'] and r['display_name']==a['displayName']
        assert r['status']=='ACTIVE' and r['normalized_phone'] is None and r['phone_verified_at'] is None and r['phone_discoverable'] is False
        assert r['bcrypt_hash_present']
    after=clean_counts();assert before==after,'Related QA tables changed during account setup'
    ids=','.join(str(r['id']) for r in rows)
    active=sql(f'SELECT count(*) FROM sessions WHERE user_id IN ({ids}) AND revoked_at IS NULL;')
    assert active==0,'Verification sessions should be logged out'
    final_status,final_health=api('GET','/health');assert final_status==200 and final_health['database']=='UP'
    report={'status':'PASS','newAccountsCreated':sum(r['creationStatus']=='CREATED' for r in results),
        'loginPass':len(results),'conflicts':[],'accounts':results,'postgresProfiles':rows,
        'beforeRelatedCounts':before,'afterRelatedCounts':after,'activeVerificationSessionsRemaining':active,
        'health':final_health,'credentialsPath':str(CREDS)}
    (OUT/'verification.json').write_text(json.dumps(report,ensure_ascii=False,indent=2),encoding='utf-8')
    print('Created/verified exactly 10 demo accounts; related QA tables unchanged; verification sessions logged out.')
if __name__=='__main__':
    try:main()
    except Exception as e:
        # Deliberately omit arbitrary exception text that could include an HTTP response or secret.
        print('SETUP_STOPPED',type(e).__name__,'Inspect non-secret conflict/status evidence; no account reset performed.')
        raise SystemExit(1)
