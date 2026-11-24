"""Live QA only. Creates synthetic accounts; credentials stay in private runtime storage."""
import asyncio
import json
import os
from pathlib import Path
import secrets
import subprocess
import urllib.request
import urllib.error
import uuid
from websockets.asyncio.client import connect

BASE = 'http://127.0.0.1:18080'
PRIVATE = Path(os.environ['LOCALAPPDATA']) / 'AndroidChatQA/runtime/ui17-accounts.json'
REPORT = Path('docs/qa/ui17_profile_privacy_overhaul/live_api_results.json')
results = []

def request(method, path, token=None, body=None, expected=200):
    headers = {'Content-Type': 'application/json'}
    if token:
        headers['Authorization'] = 'Bearer ' + token
    data = json.dumps(body).encode() if body is not None else None
    try:
        with urllib.request.urlopen(urllib.request.Request(BASE+path, data, headers, method=method), timeout=15) as r:
            status, raw = r.status, r.read()
    except urllib.error.HTTPError as e:
        status, raw = e.code, e.read()
    assert status == expected, f'{method} {path}: expected {expected}, received {status}'
    return json.loads(raw) if raw else None

def passed(name):
    results.append({'test': name, 'result': 'PASS'})

def accounts():
    if PRIVATE.exists():
        stored=json.loads(PRIVATE.read_text())
    else:
        stored=[]
        for index in range(3):
            key='ui17'+uuid.uuid4().hex[:14]
            record={'email':key+'@example.invalid','username':key,'password':secrets.token_urlsafe(24),'displayName':f'UI17 QA {index+1}'}
            response=request('POST','/auth/register',body=record,expected=201)
            record['userId']=response['user']['id']
            request('POST','/auth/logout',response['accessToken'],{'refreshToken':response['refreshToken']})
            stored.append(record)
        PRIVATE.write_text(json.dumps(stored),encoding='utf-8')
    ids=','.join(str(int(a['userId'])) for a in stored)
    # Prevent signaling-only PC checks from delivering push notifications to a previous device fixture login.
    sql=f"UPDATE device_push_tokens SET enabled=false WHERE user_id IN ({ids}) AND user_id IN (SELECT id FROM users WHERE email LIKE 'ui17%@example.invalid')"
    subprocess.run(['docker','exec','android-chat-qa-postgres','psql','-U','postgres','-d','android_chat_qa','-v','ON_ERROR_STOP=1','-c',sql],check=True,capture_output=True)
    sessions=[request('POST','/auth/login',body={'email':a['email'],'password':a['password']}) for a in stored]
    return stored,sessions

async def event(ws, kind, request_id=None, timeout=5):
    async with asyncio.timeout(timeout):
        while True:
            item=json.loads(await ws.recv())
            if item['type']==kind and (request_id is None or item.get('requestId')==request_id):
                return item['payload']

async def ws_tests(sa,sb,sc):
    ta,tb,tc=[s['accessToken'] for s in (sa,sb,sc)]
    aid,bid,cid=[s['user']['id'] for s in (sa,sb,sc)]
    conv=request('POST','/conversations/direct',ta,{'targetUserId':bid})['id']
    async with connect('ws://127.0.0.1:18080/ws/chat',additional_headers={'Authorization':'Bearer '+ta}) as a, connect('ws://127.0.0.1:18080/ws/chat',additional_headers={'Authorization':'Bearer '+tb}) as b:
        await event(a,'presence');await event(b,'presence')
        async def frame(ws,kind,payload):
            rid=uuid.uuid4().hex
            await ws.send(json.dumps({'type':kind,'requestId':rid,'timestamp':'2026-11-22T00:00:00Z','payload':payload}))
            return rid
        request('PATCH','/users/me/privacy',tb,{'messages':'FRIENDS'})
        rid=await frame(a,'message.send',{'conversationId':conv,'clientMessageId':str(uuid.uuid4()),'content':'UI17 denied synthetic','type':'TEXT'})
        assert (await event(a,'error',rid))['code']=='BLOCKED'
        passed('WS existing direct send denied by FRIENDS policy')
        request('PATCH','/users/me/privacy',tb,{'messages':'EVERYONE','readReceipts':False})
        rid=await frame(a,'message.send',{'conversationId':conv,'clientMessageId':str(uuid.uuid4()),'content':'UI17 synthetic receipt','type':'TEXT'})
        msg=await event(b,'message.created')
        mid=msg.get('message',msg)['id']
        rid=await frame(b,'receipt',{'conversationId':conv,'messageId':mid,'status':'READ'})
        await event(b,'receipt',rid)
        try:
            leaked=await event(a,'receipt',rid,timeout=.8)
            assert leaked.get('status')!='READ','READ leaked to peer'
        except TimeoutError:
            pass
        history=request('GET',f'/conversations/{conv}/messages',ta)
        assert next(x for x in history['items'] if x['id']==mid)['deliveryStatus']!='READ'
        rid=await frame(b,'receipt',{'conversationId':conv,'messageId':mid,'status':'DELIVERED'})
        own=await event(b,'receipt',rid)
        assert own['status']=='READ'
        try:
            leaked=await event(a,'receipt',rid,timeout=.8)
            assert leaked.get('status')!='READ' and not leaked.get('readAt'),'Stored READ leaked through DELIVERED replay'
        except TimeoutError:
            pass
        passed('DELIVERED replay cannot disclose a stored READ while receipts are disabled')
        passed('WS READ suppressed for peers and REST history; internal receipt acknowledged')
        request('PATCH','/users/me/privacy',tb,{'readReceipts':True})
        rid=await frame(b,'receipt',{'conversationId':conv,'messageId':mid,'status':'READ'})
        assert (await event(a,'receipt',rid))['status']=='READ'
        passed('WS READ publishes when enabled')
        request('PATCH','/users/me/privacy',tb,{'calls':'FRIENDS'})
        request('POST','/calls/invite',ta,{'calleeId':bid,'conversationId':conv,'media':'audio'},expected=403)
        passed('REST call invite respects FRIENDS')
        request('PATCH','/users/me/privacy',tb,{'calls':'EVERYONE'})
        call=request('POST','/calls/invite',ta,{'calleeId':bid,'conversationId':conv,'media':'audio'},expected=201)
        call_id=call['callId']
        rid=await frame(a,'call.signal',{'conversationId':conv,'callId':call_id,'signalType':'OFFER','targetUserId':bid,'sdpOrCandidate':'UI17 synthetic signaling; no media'})
        assert (await event(b,'call.signal',rid))['fromUserId']==aid
        passed('Authorized signaling bound to real call')
        request('PATCH','/users/me/privacy',tb,{'calls':'FRIENDS'})
        request('POST','/calls/answer',tb,{'callId':call_id},expected=403)
        rid=await frame(a,'call.signal',{'conversationId':conv,'callId':call_id,'signalType':'ICE','targetUserId':bid})
        assert (await event(a,'error',rid))['code']=='BLOCKED'
        passed('Policy change denies answer and existing signaling')
        request('PATCH','/users/me/privacy',tb,{'calls':'EVERYONE'})
        request('POST','/calls/end',ta,{'callId':call_id})
        rid=await frame(a,'call.signal',{'conversationId':conv,'callId':call_id,'signalType':'OFFER','targetUserId':bid})
        assert (await event(a,'error',rid))['code']=='BLOCKED'
        passed('Ended call cannot signal')
        rid=await frame(a,'call.signal',{'conversationId':conv,'callId':'ui17-forged-call','signalType':'OFFER','targetUserId':bid})
        assert (await event(a,'error',rid))['code']=='BLOCKED'
        passed('Forged call identifier cannot signal')
        legacy_id=str(uuid.uuid4())
        rid=await frame(a,'call.signal',{'conversationId':conv,'callId':legacy_id,'signalType':'INVITE','targetUserId':bid,'sdpOrCandidate':'AUDIO'})
        assert (await event(b,'call.signal',rid))['fromUserId']==aid
        rid=await frame(a,'call.signal',{'conversationId':conv,'callId':legacy_id,'signalType':'OFFER','targetUserId':bid,'sdpOrCandidate':'UI17 legacy synthetic offer'})
        await event(b,'call.signal',rid)
        rid=await frame(a,'call.signal',{'conversationId':conv,'callId':legacy_id,'signalType':'ANSWER','targetUserId':bid})
        assert (await event(a,'error',rid))['code']=='BLOCKED'
        rid=await frame(b,'call.signal',{'conversationId':conv,'callId':legacy_id,'signalType':'ACCEPT','targetUserId':aid})
        await event(a,'call.signal',rid)
        rid=await frame(b,'call.signal',{'conversationId':conv,'callId':legacy_id,'signalType':'ANSWER','targetUserId':aid,'sdpOrCandidate':'UI17 legacy synthetic answer'})
        await event(a,'call.signal',rid)
        rid=await frame(a,'call.signal',{'conversationId':conv,'callId':legacy_id,'signalType':'END','targetUserId':bid,'sdpOrCandidate':'must be removed'})
        ended=await event(b,'call.signal',rid)
        assert not ended.get('sdpOrCandidate')
        request('POST','/calls/answer',tb,{'callId':legacy_id},expected=409)
        passed('Shipped Android WS-first INVITE/OFFER/ACCEPT/ANSWER/END protocol persists and enforces roles')
        request('POST',f'/users/{aid}/block/calls',tb,expected=204)
        request('POST','/calls/invite',ta,{'calleeId':bid,'conversationId':conv,'media':'audio'},expected=403)
        request('POST','/conversations/direct',ta,{'targetUserId':bid})
        passed('Call-only block denies calls and preserves message channel')
        request('DELETE',f'/users/{aid}/block/calls',tb,expected=204)
        request('POST',f'/users/{aid}/block/messages',tb,expected=204)
        request('POST',f'/messages/{mid}/forward',ta,{'targetConversationId':conv,'clientMessageId':str(uuid.uuid4())},expected=403)
        passed('Forward cannot bypass message block')
        request('DELETE',f'/users/{aid}/block/messages',tb,expected=204)
    return conv

async def main():
    stored,sessions=accounts()
    sa,sb,sc=sessions;ta,tb,tc=[s['accessToken'] for s in sessions];aid,bid,cid=[s['user']['id'] for s in sessions]
    # Normalize only these newly created synthetic fixtures for reruns.
    for token in (ta,tb):
        request('PATCH','/users/me/privacy',token,{'messages':'EVERYONE','calls':'EVERYONE','readReceipts':True,'qrRequests':True,'commonGroupRequests':True,'contactCardRequests':True})
    request('GET','/users/me/privacy',expected=401)
    request('PATCH','/users/me/privacy',ta,{'calls':'INVALID'},expected=400)
    passed('Authentication and enum validation')
    request('PATCH','/users/me/personal-information/hometown',ta,{'value':'UI17 QA home','visibility':'PUBLIC'})
    request('PATCH','/users/me/personal-information/workplace',ta,{'value':'UI17 QA private work','visibility':'ONLY_ME'})
    own=request('GET','/users/me/personal-information',ta)
    other=request('GET',f'/users/{aid}/profile',tb)
    assert own['hometown']['value']=='UI17 QA home'
    assert other['personalInformation']['workplace']['value'] is None
    assert 'email' not in other['user'] and 'normalizedPhone' not in other['user']
    passed('Atomic field updates and private-field filtering')
    request('PATCH','/users/me/privacy',tb,{'qrRequests':False})
    request('POST','/friend-requests',ta,{'targetUserId':bid},expected=400)
    request('POST','/friend-requests',ta,{'targetUserId':bid,'source':'QR'},expected=400)
    proof=request('GET','/users/search?q='+stored[1]['username'],ta)['items'][0]['discoveryToken']
    request('POST','/friend-requests',tc,{'targetUserId':bid,'discoveryToken':proof},expected=400)
    resolved=request('POST','/users/resolve-profile',ta,{'payload':f'androidchat://profile/{bid}'})
    assert resolved['user']['id']==bid and resolved['discoveryToken'] is None
    request('PATCH','/users/me/privacy',tb,{'commonGroupRequests':False})
    request('GET',f'/users/{bid}/common-group-proof',ta,expected=403)
    request('PATCH','/users/me/privacy',tb,{'commonGroupRequests':True})
    passed('No-proof, spoofed source, wrong viewer, disabled QR and disabled common-group source denied')
    request('PATCH','/users/me/privacy',tb,{'qrRequests':True})
    resolved=request('POST','/users/resolve-profile',ta,{'payload':f'androidchat://profile/{bid}'})
    assert resolved['discoveryToken']
    request('GET','/users/me',resolved['discoveryToken'],expected=401)
    request('POST','/users/resolve-profile',ta,{'payload':f'androidchat://profile/{bid}?accessToken=x'},expected=400)
    passed('Stable public QR resolves under authentication with safe payload validation')
    conv=await ws_tests(sa,sb,sc)
    # CONTACTS uses callee-initiated message history; an unsolicited incoming message cannot authorize itself.
    request('PATCH','/users/me/privacy',tb,{'calls':'CONTACTS'})
    request('POST','/calls/invite',ta,{'calleeId':bid,'conversationId':conv,'media':'audio'},expected=403)
    request('PATCH','/users/me/privacy',ta,{'calls':'CONTACTS'})
    allowed=request('POST','/calls/invite',tb,{'calleeId':aid,'conversationId':conv,'media':'audio'},expected=201)
    request('POST','/calls/end',tb,{'callId':allowed['callId']})
    passed('CONTACTS requires callee-initiated direct history, not caller spam')
    request('POST','/calls/group/invite',ta,{'conversationId':conv,'participantIds':[bid],'media':'audio'},expected=403)
    passed('Group-call endpoint cannot bypass privacy with a DIRECT conversation')
    group=request('POST','/conversations/group',ta,{'name':'UI17 QA source verification','memberIds':[bid,cid]},expected=201)
    common=request('GET',f'/users/{bid}/common-group-proof',ta)
    assert common['source']=='COMMON_GROUP' and common['discoveryToken']
    invite=request('POST','/friend-requests',ta,{'targetUserId':bid,'source':'COMMON_GROUP','discoveryToken':common['discoveryToken']},expected=201)
    request('DELETE',f"/friend-requests/{invite['id']}",ta,expected=204)
    request('PATCH','/users/me/privacy',tb,{'commonGroupRequests':False})
    request('POST','/friend-requests',ta,{'targetUserId':bid,'source':'COMMON_GROUP','discoveryToken':common['discoveryToken']},expected=403)
    request('PATCH','/users/me/privacy',tb,{'commonGroupRequests':True})
    passed('Actual common group issues proof; current disabled policy rejects older proof')
    card=request('POST','/users/me/contact-card',tb,{})['payload']
    card_result=request('POST','/users/resolve-profile',ta,{'payload':card})
    invite=request('POST','/friend-requests',ta,{'targetUserId':bid,'source':'CONTACT_CARD','discoveryToken':card_result['discoveryToken']},expected=201)
    request('DELETE',f"/friend-requests/{invite['id']}",ta,expected=204)
    prefix,signature=card.rsplit('.',1)
    tampered=prefix+'.'+('A' if signature[0]!='A' else 'B')+signature[1:]
    request('POST','/users/resolve-profile',ta,{'payload':tampered},expected=400)
    passed('Signed owner contact card resolves and authorizes actual request; tampering denied')
    request('PATCH','/users/me/privacy',ta,{'calls':'EVERYONE'})
    request('PATCH','/users/me/privacy',tb,{'calls':'EVERYONE'})
    # Seed owner-only UI block lists using a separate fixture, with no existing-demo mutations.
    request('POST',f'/users/{cid}/block/messages',ta,expected=204)
    request('POST',f'/users/{cid}/block/calls',ta,expected=204)
    device=dict(stored[0],peerId=cid,resolveId=bid,conversationId=conv)
    (PRIVATE.parent/'ui17-device.json').write_text(json.dumps(device),encoding='utf-8')
    passed('Synthetic device fixture ready')
    REPORT.write_text(json.dumps({'results':results,'passed':len(results),'qaUserIds':[aid,bid,cid]},indent=2),encoding='utf-8')
    for s in sessions:
        request('POST','/auth/logout',s['accessToken'],{'refreshToken':s['refreshToken']})
    print(f'Live tests PASS: {len(results)}; private device fixture prepared.')

if __name__=='__main__':
    asyncio.run(main())
