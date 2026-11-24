"""Create only explicit UI19 synthetic QA fixtures; never prints or persists tokens in the repo."""
import asyncio,datetime,hashlib,io,json,os,uuid
from pathlib import Path
import urllib.request
import urllib.error
from PIL import Image,ImageDraw
from websockets.asyncio.client import connect

BASE='http://127.0.0.1:18080'
PRIVATE=Path(os.environ['LOCALAPPDATA'])/'AndroidChatQA/runtime'
OUT=Path('docs/qa/ui19_direct_chat_info')

async def main():
    accounts=json.loads((PRIVATE/'ui17-accounts.json').read_text())
    assert [a['userId'] for a in accounts]==[138,139,140]
    assert all(a['email'].startswith('ui17') and a['email'].endswith('@example.invalid') for a in accounts)
    qa=json.loads((PRIVATE/'ui18-device.json').read_text())
    def raw(method,path,headers=None,body=None):
        req=urllib.request.Request(BASE+path,body,headers or {},method=method)
        with urllib.request.urlopen(req,timeout=20) as response:return response.read()
    session=json.loads(raw('POST','/auth/login',{'Content-Type':'application/json'},json.dumps({k:accounts[0][k] for k in ('email','password')}).encode()))
    h={'Authorization':'Bearer '+session['accessToken']}
    def api(method,path,**kw):
        headers=dict(h)
        if 'files' in kw:
            boundary='ui19'+uuid.uuid4().hex;body=b''
            for key,value in kw.get('data',{}).items():body+=f'--{boundary}\r\nContent-Disposition: form-data; name="{key}"\r\n\r\n{value}\r\n'.encode()
            for key,(name,mime_bytes,mime) in kw['files'].items():body+=f'--{boundary}\r\nContent-Disposition: form-data; name="{key}"; filename="{name}"\r\nContent-Type: {mime}\r\n\r\n'.encode()+mime_bytes+b'\r\n'
            body+=f'--{boundary}--\r\n'.encode();headers['Content-Type']='multipart/form-data; boundary='+boundary
        else:body=json.dumps(kw['json']).encode() if 'json' in kw else None;headers['Content-Type']='application/json'
        response=raw(method,path,headers,body)
        return json.loads(response) if response else None
    try:
        # Separate add-member fixture avoids changing demo friendships or existing UI17 group membership.
        title='UI19 QA add target '+uuid.uuid4().hex[:6]
        suffix=uuid.uuid4().hex[:10]
        helper=api('POST','/auth/register',json={'email':'ui19_'+suffix+'@example.invalid','username':'ui19_'+suffix,'displayName':'UI19 QA helper','password':uuid.uuid4().hex})
        raw('POST','/auth/logout',{'Authorization':'Bearer '+helper['accessToken'],'Content-Type':'application/json'},json.dumps({'refreshToken':helper['refreshToken']}).encode())
        group=api('POST','/conversations/group',json={'name':title,'memberIds':[140,helper['user']['id']]})
        qa.update(addGroupId=group['id'],addGroupTitle=title)
        image=Image.new('RGB',(640,400),'#c5defc');ImageDraw.Draw(image).text((30,30),'ANDROID CHAT / UI19 QA ONLY',fill='#153f72')
        b=io.BytesIO();image.save(b,format='PNG')
        fixtures=[('UI19_QA_image.png','image/png','IMAGE',b.getvalue()),('UI19_QA_notes.txt','text/plain','FILE',b'UI19 synthetic QA document. No personal information.\n'*40)]
        evidence=[]
        async with connect('ws://127.0.0.1:18080/ws/chat',additional_headers=h) as ws:
            for name,mime,kind,content in fixtures:
                media=api('POST','/media/upload',files={'file':(name,content,mime)},data={'conversationId':str(qa['directId'])})
                rid=uuid.uuid4().hex
                await ws.send(json.dumps({'type':'message.send','requestId':rid,'timestamp':datetime.datetime.now(datetime.timezone.utc).isoformat(),'payload':{'clientMessageId':str(uuid.uuid4()),'conversationId':qa['directId'],'type':kind,'content':name,'mediaRef':media['id'],'metadata':{'fileName':name,'mimeType':mime,'byteSize':len(content)}}}))
                async with asyncio.timeout(10):
                    while True:
                        event=json.loads(await ws.recv())
                        if event.get('requestId')==rid:
                            assert event['type']=='message.ack',event.get('type');break
                downloaded=raw('GET',f"/media/{media['id']}/download",h)
                assert downloaded==content
                evidence.append({'name':name,'mediaId':media['id'],'sha256':hashlib.sha256(content).hexdigest(),'bytes':len(content),'downloadIntegrity':'PASS'})
        (PRIVATE/'ui19-device.json').write_text(json.dumps(qa))
        (OUT/'fixture_evidence.json').write_text(json.dumps({'syntheticUsers':[138,139,140],'groupId':group['id'],'directId':qa['directId'],'fixtures':evidence},indent=2))
        print('UI19 synthetic fixtures created; credentials retained outside repository.')
    finally:api('POST','/auth/logout',json={'refreshToken':session['refreshToken']})

if __name__=='__main__':asyncio.run(main())
