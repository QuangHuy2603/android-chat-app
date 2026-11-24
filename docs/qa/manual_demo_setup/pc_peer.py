"""Interactive real localhost QA peer. No messages/relations are created at startup.

Credentials read only from the current-user-protected file outside the repository.
Commands that mutate QA data run only after the operator types /accept or /send.
"""
import argparse,base64,datetime,json,os,secrets,socket,struct,threading,urllib.request,urllib.error,uuid
from pathlib import Path
BASE='http://127.0.0.1:18080'
class NoRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self,*args,**kwargs):return None
def api(method,path,body=None,auth=None):
    headers={'Content-Type':'application/json'}
    if auth:headers['Authorization']='Bearer '+auth['accessToken']
    req=urllib.request.Request(BASE+path,json.dumps(body).encode() if body is not None else None,headers,method=method)
    try:
        with urllib.request.build_opener(NoRedirect).open(req,timeout=15) as r:
            data=r.read();return r.status,json.loads(data) if data else {}
    except urllib.error.HTTPError as e:
        # Do not print auth responses, credentials, JWTs or refresh tokens.
        return e.code,{}
class SocketPeer:
    def __init__(self,token):
        self.lock=threading.Lock();self.s=socket.create_connection(('127.0.0.1',18080),10)
        key=base64.b64encode(secrets.token_bytes(16)).decode()
        self.s.sendall(('GET /ws/chat HTTP/1.1\r\nHost: 127.0.0.1:18080\r\nUpgrade: websocket\r\nConnection: Upgrade\r\nSec-WebSocket-Version: 13\r\nSec-WebSocket-Key: '+key+'\r\nAuthorization: Bearer '+token+'\r\n\r\n').encode())
        header=b''
        while not header.endswith(b'\r\n\r\n'):
            part=self.s.recv(1)
            if not part:raise RuntimeError('WebSocket handshake closed')
            header+=part
            if len(header)>16384:raise RuntimeError('Unexpected handshake size')
        if b' 101 ' not in header.split(b'\r\n',1)[0]:
            self.s.close();raise RuntimeError('WebSocket handshake rejected')
        self.s.settimeout(None)
    def frame(self,opcode,data):
        mask=secrets.token_bytes(4);n=len(data)
        length=bytes([n|128]) if n<126 else bytes([126|128])+struct.pack('!H',n) if n<65536 else bytes([127|128])+struct.pack('!Q',n)
        with self.lock:self.s.sendall(bytes([128|opcode])+length+mask+bytes(b^mask[i%4] for i,b in enumerate(data)))
    def readn(self,n):
        result=b''
        while len(result)<n:
            part=self.s.recv(n-len(result))
            if not part:raise EOFError()
            result+=part
        return result
    def listen(self,stop):
        fragments=b''
        try:
            while not stop.is_set():
                a,b=self.readn(2);n=b&127
                if n==126:n=struct.unpack('!H',self.readn(2))[0]
                if n==127:n=struct.unpack('!Q',self.readn(8))[0]
                if n>1048576:raise RuntimeError('Unexpected frame size')
                mask=self.readn(4) if b&128 else None
                data=self.readn(n)
                if mask:data=bytes(v^mask[i%4] for i,v in enumerate(data))
                opcode=a&15
                if opcode==8:break
                if opcode==9:self.frame(10,data);continue
                if opcode==10:continue
                if opcode==1:fragments=data
                elif opcode==0:fragments+=data
                else:continue
                if not a&128:continue
                event=json.loads(fragments);p=event.get('payload',{});kind=event.get('type')
                if kind=='message.created':
                    safe={k:p.get(k) for k in ('id','conversationId','senderId','type','content','mediaRef','metadata')}
                    print('\nRECEIVED',json.dumps(safe,ensure_ascii=False),flush=True)
                elif kind=='message.ack':print('\nACK',json.dumps(p,ensure_ascii=False),flush=True)
                elif kind=='error':print('\nWS_ERROR',p.get('code','UNKNOWN'),flush=True)
        except Exception as e:
            if not stop.is_set():print('\nWS stopped:',type(e).__name__,'Reopen client if needed.',flush=True)
    def close(self):
        try:self.s.shutdown(socket.SHUT_RDWR)
        except OSError:pass
        self.s.close()
def main():
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--account',choices=['demo02','demo03'],default='demo02')
    parser.add_argument('--credentials',type=Path,default=Path(os.environ['LOCALAPPDATA'])/'AndroidChatQA/manual-demo-accounts/credentials.json')
    args=parser.parse_args()
    account=next(x for x in json.loads(args.credentials.read_text(encoding='utf-8'))['accounts'] if x['username']==args.account)
    assert account['email']==args.account+'@example.invalid' and account['loginVerification']=='PASS'
    status,auth=api('POST','/auth/login',{'email':account['email'],'password':account['password'],
        'deviceName':'Manual QA PC peer','clientPlatform':'qa-pc'})
    if status!=200:raise RuntimeError('QA login failed; HTTP '+str(status))
    peer=None;stop=threading.Event();thread=None
    try:
        assert auth['user']['id']==account['userId'] and auth['user']['username']==args.account
        peer=SocketPeer(auth['accessToken'])
        thread=threading.Thread(target=peer.listen,args=(stop,),daemon=True);thread.start()
        print('Connected real QA peer:',args.account,'userId='+str(account['userId']))
        print('No friend/conversation/message created at startup.')
        print('/requests | /accept REQUEST_ID | /conversations | /send CONVERSATION_ID QA text | /quit')
        while True:
            command=input('peer> ').strip()
            if command in ('/quit','/exit'):break
            if command=='/requests':
                code,result=api('GET','/friend-requests?direction=incoming',auth=auth)
                print('HTTP',code)
                for item in result.get('items',[]):
                    print('requestId='+str(item['id']),'sender='+item['sender']['username'],'status='+item['status'])
            elif command.startswith('/accept '):
                rid=command.split(maxsplit=1)[1]
                code,incoming=api('GET','/friend-requests?direction=incoming',auth=auth)
                matching=[x for x in incoming.get('items',[]) if str(x['id'])==rid and x['sender']['username'] in {f'demo{i:02d}' for i in range(1,11)} and x['status']=='PENDING']
                if code!=200 or len(matching)!=1:print('No matching pending QA request; no action.');continue
                code,_=api('POST','/friend-requests/'+rid+'/accept',{},auth)
                print('Explicit accept HTTP',code)
            elif command=='/conversations':
                code,result=api('GET','/conversations',auth=auth);print('HTTP',code)
                for item in result.get('items',[]):print({k:item.get(k) for k in ('id','type','name','peerUserId')})
            elif command.startswith('/send '):
                pieces=command.split(maxsplit=2)
                if len(pieces)!=3 or not pieces[1].isdigit() or not pieces[2].startswith('QA'):
                    print('Use /send numeric_conversation_id QA synthetic text');continue
                cid=int(pieces[1]);text=pieces[2]
                code,convs=api('GET','/conversations',auth=auth)
                if code!=200 or not any(x['id']==cid for x in convs.get('items',[])):
                    print('Conversation not visible to this QA user; no send.');continue
                event={'type':'message.send','requestId':str(uuid.uuid4()),
                    'timestamp':datetime.datetime.now(datetime.timezone.utc).isoformat(),
                    'payload':{'clientMessageId':str(uuid.uuid4()),'conversationId':cid,'type':'TEXT','content':text}}
                peer.frame(1,json.dumps(event).encode());print('Sent explicitly; wait for ACK and check A71.')
            elif command:print('Unknown command; no action.')
    finally:
        stop.set()
        if peer:peer.close()
        if thread:thread.join(2)
        status,result=api('POST','/auth/logout',{'refreshToken':auth['refreshToken']},auth)
        print('PC verification session logout:', 'PASS' if status==200 and result.get('revoked') else 'NOT_CONFIRMED')
if __name__=='__main__':
    try:main()
    except (KeyboardInterrupt,EOFError):print('\nPC peer closed.')
    except Exception as e:print('PC_PEER_STOPPED',type(e).__name__,'No credential/response dump.');raise SystemExit(1)
