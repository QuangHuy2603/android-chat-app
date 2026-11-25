"""Separate synthetic-message regression; never creates conversations or changes privacy/membership."""
import asyncio,json,os,uuid,urllib.request,datetime
from pathlib import Path
from websockets.asyncio.client import connect
base='http://127.0.0.1:18080'
private=Path(os.environ['LOCALAPPDATA'])/'AndroidChatQA/runtime'
def api(method,path,body=None,token=None):
    headers={'Content-Type':'application/json'}
    if token:headers['Authorization']='Bearer '+token
    req=urllib.request.Request(base+path,json.dumps(body).encode() if body else None,headers,method=method)
    with urllib.request.urlopen(req,timeout=15) as response:return json.load(response)
async def event(ws,kind,rid=None):
    async with asyncio.timeout(5):
        while True:
            item=json.loads(await ws.recv())
            if item['type']==kind and (rid is None or item.get('requestId')==rid):return item['payload']
async def main():
    accounts=json.loads((private/'ui17-accounts.json').read_text());qa=json.loads((private/'ui18-device.json').read_text())
    assert all(a['email'].startswith('ui17') and a['email'].endswith('@example.invalid') for a in accounts)
    sessions=[api('POST','/auth/login',{'email':a['email'],'password':a['password']}) for a in accounts[:2]]
    ta,tb=[s['accessToken'] for s in sessions];results=[]
    try:
        members=api('GET',f"/conversations/{qa['groupId']}/members",token=ta)
        assert {m['userId'] for m in members}=={a['userId'] for a in accounts}
        async with connect('ws://127.0.0.1:18080/ws/chat',additional_headers={'Authorization':'Bearer '+ta}) as a,connect('ws://127.0.0.1:18080/ws/chat',additional_headers={'Authorization':'Bearer '+tb}) as b:
            await event(a,'presence');await event(b,'presence')
            async def send(ws,conv,content):
                rid=uuid.uuid4().hex
                await ws.send(json.dumps({'type':'message.send','requestId':rid,'timestamp':datetime.datetime.now(datetime.timezone.utc).isoformat(),'payload':{'clientMessageId':str(uuid.uuid4()),'conversationId':conv,'type':'TEXT','content':content}}))
                return rid
            for name,sender,receiver,conv in [('direct A to B',a,b,qa['directId']),('group A to B',a,b,qa['groupId']),('group B to A',b,a,qa['groupId'])]:
                content='UI18 synthetic regression '+name+' '+uuid.uuid4().hex[:8]
                rid=await send(sender,conv,content);await event(sender,'message.ack',rid)
                while True:
                    payload=await event(receiver,'message.created')
                    message=payload.get('message',payload)
                    if message.get('content')==content:break
                assert message['conversationId']==conv
                results.append({'test':name,'result':'PASS','messageId':message['id']})
            # Respect the existing UI17 recipient policy; do not alter preferences to force a test pass.
            prefs=api('GET','/users/me/privacy',token=ta)
            if prefs['messages']=='FRIENDS':
                rid=await send(b,qa['directId'],'UI18 synthetic denied reverse direct')
                assert (await event(b,'error',rid))['code']=='BLOCKED'
                results.append({'test':'reverse direct respects existing recipient privacy','result':'PASS_EXPECTED_DENIAL'})
        assert members==api('GET',f"/conversations/{qa['groupId']}/members",token=ta)
        Path('docs/qa/ui18_group_info_topbar/message_regression.json').write_text(json.dumps({'results':results,'membershipUnchanged':True,'newConversations':0,'privacyChanged':False,'hardwareCalls':False},indent=2))
        print('Live message regression PASS; three synthetic TEXT messages on existing QA conversations; membership/privacy unchanged.')
    finally:
        for session in sessions:api('POST','/auth/logout',{'refreshToken':session['refreshToken']},session['accessToken'])
if __name__=='__main__':asyncio.run(main())
