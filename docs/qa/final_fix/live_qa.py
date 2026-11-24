"""Live QA only: localhost:18080, synthetic users; credentials stay in memory."""
import urllib.request, urllib.error, json, secrets, uuid, socket, base64, struct, os
BASE='http://127.0.0.1:18080'
results=[]
def req(method,path,body=None,user=None,expected=200,raw=None,ctype=None):
    headers={}
    if user: headers['Authorization']='Bearer '+user['accessToken']
    if body is not None: raw=json.dumps(body).encode();ctype='application/json'
    if ctype:headers['Content-Type']=ctype
    try:
        with urllib.request.urlopen(urllib.request.Request(BASE+path,data=raw,headers=headers,method=method),timeout=15) as r: status=r.status;data=r.read()
    except urllib.error.HTTPError as e:status=e.code;data=e.read()
    ok=status in (expected if isinstance(expected,list) else [expected])
    results.append({'test':method+' '+path.split('?')[0],'expected':expected,'actual':status,'pass':ok})
    if not ok: print('FAIL',method,path,status,data[:300].decode(errors='replace'))
    try:return json.loads(data)
    except:return data
class WS:
    def __init__(self,u):
        self.s=socket.create_connection(('127.0.0.1',18080),5);self.s.settimeout(8)
        key=base64.b64encode(secrets.token_bytes(16)).decode()
        self.s.sendall(('GET /ws/chat HTTP/1.1\r\nHost: 127.0.0.1:18080\r\nUpgrade: websocket\r\nConnection: Upgrade\r\nSec-WebSocket-Key: '+key+'\r\nSec-WebSocket-Version: 13\r\nAuthorization: Bearer '+u['accessToken']+'\r\n\r\n').encode())
        h=b''
        while not h.endswith(b'\r\n\r\n'):h+=self.s.recv(1)
        assert b' 101 ' in h.split(b'\r\n')[0], 'WS handshake rejected'
    def send(self,t,p):
        d=json.dumps({'type':t,'requestId':str(uuid.uuid4()),'timestamp':'2026-11-16T12:00:00Z','payload':p}).encode();m=secrets.token_bytes(4);n=len(d)
        self.s.sendall(bytes([129,128 | (n if n<126 else 126 if n<65536 else 127)])+(b'' if n<126 else struct.pack('!H',n) if n<65536 else struct.pack('!Q',n))+m+bytes(v^m[i%4] for i,v in enumerate(d)))
    def readn(self,n):
        d=b''
        while len(d)<n:
            b=self.s.recv(n-len(d))
            if not b:raise EOFError()
            d+=b
        return d
    def event(self,t):
        for _ in range(30):
            a,b=self.readn(2);n=b&127
            if n==126:n=struct.unpack('!H',self.readn(2))[0]
            if n==127:n=struct.unpack('!Q',self.readn(8))[0]
            d=self.readn(n)
            if a&15==8:raise EOFError('closed')
            if a&15!=1:continue
            e=json.loads(d)
            if e['type']==t:return e['payload']
        raise AssertionError('event missing '+t)
    def close(self):self.s.close()
def check(name,condition):
    results.append({'test':name,'pass':bool(condition)})
    if not condition:print('FAIL',name)
def run():
    h=req('GET','/health');check('database UP',h.get('database')=='UP')
    req('GET','/users/me',expected=401)
    req('GET','/users/me',user={'accessToken':'invalid'},expected=401)
    suffix=secrets.token_hex(4);pw=secrets.token_urlsafe(24)+'Aa1!';users=[]
    for tag in 'abcd':
        users.append(req('POST','/auth/register',{'email':f'qa{tag}{suffix}@example.invalid','password':pw,'username':f'qa{tag}{suffix}','displayName':'QA '+tag},expected=201))
    a,b,c,d=users
    aid,bid,cid=[u['user']['id'] for u in users[:3]]
    req('POST','/auth/login',{'email':f'qaa{suffix}@example.invalid','password':pw})
    req('PATCH','/users/me',{'displayName':'QA Updated'},a)
    phone='+1415'+str(secrets.randbelow(9000000)+1000000)
    code=req('POST','/users/me/phone-verification',{'phone':phone},a)['developmentCode']
    req('GET','/users/by-phone?phone='+urllib.parse.quote(phone),user=b,expected=404)
    req('POST','/users/me/phone-verification/verify',{'phone':phone,'code':code},a)
    req('GET','/users/by-phone?phone='+urllib.parse.quote(phone),user=b,expected=404)
    req('PATCH','/users/me/phone-discovery',{'discoverable':True},a)
    public=req('GET','/users/by-phone?phone='+urllib.parse.quote(phone),user=b);check('phone privacy','normalizedPhone' not in public)
    fr=req('POST','/friend-requests',{'targetUserId':bid},a,201);req('POST',f"/friend-requests/{fr['id']}/accept",{},b)
    fr=req('POST','/friend-requests',{'targetUserId':cid},a,201);req('POST',f"/friend-requests/{fr['id']}/reject",{},c)
    direct=req('POST','/conversations/direct',{'targetUserId':bid},a);conv=direct['id']
    group=req('POST','/conversations/group',{'name':'QA Group','memberIds':[bid,cid]},a,201);gid=group['id']
    req('GET',f'/conversations/{gid}/messages',user=d,expected=[403,404])
    wa,wb=WS(a),WS(b)
    def send(w,co):w.send('message.send',{'clientMessageId':str(uuid.uuid4()),'conversationId':co,'type':'TEXT','content':'QA synthetic persistence'});return w.event('message.ack')
    ack=send(wa,conv);mid=ack['messageId'];check('WS ACK',ack['status']=='ACCEPTED')
    for status in ['DELIVERED','READ']:
        wb.send('receipt',{'conversationId':conv,'messageId':mid,'status':status});check('receipt '+status,wb.event('receipt')['status']==status)
    req('POST',f'/users/{bid}/block',user=a,expected=204)
    req('POST','/conversations/direct',{'targetUserId':aid},b,403)
    req('POST',f'/messages/{mid}/forward',{'targetConversationId':conv,'clientMessageId':str(uuid.uuid4())},b,403)
    wb.send('message.send',{'clientMessageId':str(uuid.uuid4()),'conversationId':conv,'type':'TEXT','content':'blocked'});check('WS block',wb.event('error')['code']=='BLOCKED')
    check('group unaffected',send(wa,gid)['status']=='ACCEPTED')
    req('DELETE',f'/users/{bid}/block',user=a,expected=204);check('unblock',send(wb,conv)['status']=='ACCEPTED')
    wa.close();wb.close()
    boundary='qa'+suffix;blob=b'%PDF-1.4\nQA synthetic\n%%EOF\n'
    raw=(f'--{boundary}\r\nContent-Disposition: form-data; name="conversationId"\r\n\r\n{conv}\r\n--{boundary}\r\nContent-Disposition: form-data; name="file"; filename="qa.pdf"\r\nContent-Type: application/pdf\r\n\r\n').encode()+blob+f'\r\n--{boundary}--\r\n'.encode()
    media=req('POST','/media/upload',user=a,expected=201,raw=raw,ctype='multipart/form-data; boundary='+boundary);mediaid=media['id']
    check('download bytes',req('GET',f'/media/{mediaid}/download',user=b)==blob)
    req('GET',f'/media/{mediaid}/download',user=c,expected=404)
    old=a['refreshToken'];fresh=req('POST','/auth/refresh',{'refreshToken':old});req('POST','/auth/refresh',{'refreshToken':old},expected=401)
    req('POST','/auth/logout',{'refreshToken':fresh['refreshToken']},fresh);req('GET','/users/me',user=fresh,expected=401)
    req('POST','/auth/refresh',{'refreshToken':fresh['refreshToken']},expected=401)
    # Save token-bearing continuation state outside repository with restrictive permissions.
    state=os.path.join(os.environ['LOCALAPPDATA'],'Temp','android-chat-qa-postgres','live-state.json')
    with open(state,'w') as f:json.dump({'user':b,'conv':conv,'media':mediaid,'message':mid},f)
    os.chmod(state,0o600)
try:run()
finally:
    with open(os.path.join(os.path.dirname(__file__),'live-results.json'),'w') as f:json.dump(results,f,indent=2)
    print('LIVE CHECKS',len(results),'PASS',sum(r['pass'] for r in results),'FAIL',sum(not r['pass'] for r in results))

