"""Run after the A71 avatar fixture upload. Never writes owner A's profile."""
import json
import urllib.request
import urllib.error
from pathlib import Path
from ui17_live_privacy import request, BASE, PRIVATE

def main():
    accounts=json.loads(PRIVATE.read_text())
    owner,peer=accounts[:2]
    session=request('POST','/auth/login',body={'email':peer['email'],'password':peer['password']})
    token=session['accessToken']
    try:
        avatar=request('GET',f"/users/{owner['userId']}/profile",token)['user']['avatarUrl']
        assert avatar, 'Run A71 avatar upload fixture first'
        request('PATCH','/users/me',token,{'avatarUrl':avatar},expected=400)
        request('GET',f"/users/{owner['userId']}/avatar-history",token,expected=404)
        request('GET','/users/me/avatar-history',expected=401)
        results=[{'test':'Owner-only history and cross-owner avatar URL rejection','result':'PASS'}]
        for name,data,expected in [('Non-image upload',b'UI17 synthetic plain text',400),('Oversize avatar',b'x'*(5*1024*1024+1),413)]:
            req=urllib.request.Request(BASE+'/users/me/avatar',data,{'Authorization':'Bearer '+token,'Content-Type':'image/png'},method='POST')
            try:
                with urllib.request.urlopen(req,timeout=20) as response:status=response.status
            except urllib.error.HTTPError as error:status=error.code
            assert status==expected,(name,status)
            results.append({'test':name,'result':'PASS','status':status})
        Path('docs/qa/ui17_profile_privacy_overhaul/avatar_security_results.json').write_text(json.dumps(results,indent=2))
        print('Avatar security PASS: 3')
    finally:
        request('POST','/auth/logout',token,{'refreshToken':session['refreshToken']})

if __name__=='__main__':main()
