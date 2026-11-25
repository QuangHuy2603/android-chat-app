import json,secrets,uuid,urllib.request,urllib.error,subprocess
from pathlib import Path
base='http://127.0.0.1:18080'
out=Path('docs/qa/ui15_other_user_profile')
def api(method,path,body=None,token=None):
 req=urllib.request.Request(base+path,data=json.dumps(body).encode() if body is not None else None,method=method,headers={'Content-Type':'application/json',**({'Authorization':'Bearer '+token} if token else {})})
 try:
  with urllib.request.urlopen(req,timeout=15) as r:
   data=json.load(r) if r.status!=204 else None
   if path.endswith('/profile'):
    assert 'email' not in data['user'] and 'normalizedPhone' not in data['user']
    assert r.headers.get('Cache-Control')=='no-store'
    data=data['personalInformation']
   return r.status,data
 except urllib.error.HTTPError as e:
  raw=e.read(); return e.code,json.loads(raw) if raw else None
results={}
def check(name,condition):
 results[name]='PASS' if condition else 'FAIL'
 if not condition: raise AssertionError(name)
accounts=[]
for suffix in ['a','b','c']:
 key='ui15'+uuid.uuid4().hex[:12]
 pw=secrets.token_urlsafe(20)
 status,user=api('POST','/auth/register',{'email':key+'@example.invalid','password':pw,'username':key,'displayName':'UI14 QA '+suffix})
 check('register_'+suffix,status==201)
 accounts.append(user)
a,b,c=accounts
id=a['user']['id']; tok=a['accessToken']; path='/users/me/personal-information'; peer=f'/users/{id}/profile'
status,empty=api('GET',path,token=tok);check('default_private',status==200 and all(x['visibility']=='ONLY_ME' for x in empty.values()))
fields={k:{'value':v,'visibility':vis} for k,v,vis in [('livingPlace','QA synthetic city','PUBLIC'),('hometown','QA synthetic hometown','FRIENDS'),('birthDate','2000-02-29','ONLY_ME'),('relationshipStatus','SINGLE','ONLY_ME'),('gender','OTHER','ONLY_ME'),('workplace','QA synthetic organization','FRIENDS'),('occupation','QA synthetic role','PUBLIC')]}
status,saved=api('PATCH',path,fields,tok);check('save_seven_fields',status==200 and saved==fields)
status,owner=api('GET',path,token=tok);check('owner_read_after_save',owner==fields)
status,view=api('GET',peer,token=c['accessToken']);check('stranger_filtered',status==200 and view['livingPlace']['value']==fields['livingPlace']['value'] and view['birthDate']['value'] is None and view['hometown']['value'] is None)
status,fr=api('POST','/friend-requests',{'targetUserId':b['user']['id']},tok);check('request_created',status==201)
status,pending=api('GET',peer,token=b['accessToken']);check('pending_not_friend',pending['hometown']['value'] is None)
status,_=api('POST',f"/friend-requests/{fr['id']}/accept",{},b['accessToken']);check('friend_accept',status==200)
status,friend=api('GET',peer,token=b['accessToken']);check('friend_fields_only',friend['hometown']['value']==fields['hometown']['value'] and friend['birthDate']['value'] is None)
status,_=api('DELETE',f"/friends/{b['user']['id']}",token=tok);check('unfriend',status in (200,204))
status,view=api('GET',peer,token=b['accessToken']);check('unfriend_revokes_field',view['hometown']['value'] is None)
status,_=api('POST',f"/users/{b['user']['id']}/block",{},tok);check('block',status in (200,201,204))
status,_=api('GET',peer,token=b['accessToken']);check('block_denies_profile',status in (403,404))
status,_=api('GET',peer);check('anonymous_denied',status==401)
status,_=api('PATCH',peer,fields,c['accessToken']);check('other_profile_write_not_supported',status in (404,405))
status,search=api('GET','/users/search?q='+a['user']['username'],token=c['accessToken']);check('search_no_fields','personal_information' not in json.dumps(search) and 'QA synthetic' not in json.dumps(search))
invalid=dict(fields);invalid['birthDate']={'value':'2099-01-01','visibility':'PUBLIC'}
status,_=api('PATCH',path,invalid,tok);check('future_date_rejected',status==400)
status,after=api('GET',path,token=tok);check('failed_save_atomic',after==fields)
status,other=api('GET',path,token=c['accessToken']);check('account_isolation',all(f['value'] is None for f in other.values()))
q="SELECT personal_information::text FROM users WHERE id="+str(id)
raw=subprocess.check_output(['docker','--context','desktop-linux','exec','android-chat-qa-postgres','psql','-U','postgres','-d','android_chat_qa','-At','-c',q])
check('postgres_row_matches',json.loads(raw)==fields)
(out/'live-results.json').write_text(json.dumps({'results':results,'fixtureUserIds':[u['user']['id'] for u in accounts]},indent=2))
# Revoke only the test-created sessions. Synthetic fixture records remain for persistence verification.
for u in accounts: api('POST','/auth/logout',{'refreshToken':u['refreshToken']},u['accessToken'])
print('UI15 live API / real PostgreSQL:',len(results),'PASS; fixture IDs:',[u['user']['id'] for u in accounts])

