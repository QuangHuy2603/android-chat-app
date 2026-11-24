import asyncio
import json
import time
import urllib.request
import uuid
import websockets

def login_client_b():
    url = "http://127.0.0.1:8080/auth/login"
    payload = json.dumps({
        "email": "client_b@example.com",
        "password": "password12345"
    }).encode("utf-8")
    req = urllib.request.Request(url, data=payload, headers={"Content-Type": "application/json"})
    with urllib.request.urlopen(req) as res:
        data = json.loads(res.read().decode("utf-8"))
        return data["accessToken"]

async def send_1to1_message(conv_id=1, custom_text=None):
    token = login_client_b()
    print(f"[Client B] Logged in successfully. Token: {token[:20]}...")
    
    ws_url = "ws://127.0.0.1:8080/ws/chat"
    headers = {"Authorization": f"Bearer {token}"}
    
    text = custom_text or "Client B (PC): Xin chao Client A! Day la tin nhan 1-1 xac minh truc tiep tren thiet bi that qua PostgreSQL."
    
    async with websockets.connect(ws_url, additional_headers=headers) as ws:
        print("[Client B] Connected to WebSocket /ws/chat")
        
        # Read initial presence messages
        init_frame = await asyncio.wait_for(ws.recv(), timeout=3.0)
        print(f"[Client B] Received initial frame: {init_frame[:100]}...")
        
        # Send 1-1 message to conversation
        client_msg_id = str(uuid.uuid4())
        envelope = {
            "type": "message.send",
            "requestId": f"req-{client_msg_id}",
            "timestamp": time.strftime("%Y-%m-%dT%H:%M:%SZ", time.gmtime()),
            "payload": {
                "conversationId": conv_id,
                "clientMessageId": client_msg_id,
                "type": "TEXT",
                "content": text,
                "mediaRef": None,
                "replyToId": None,
                "forwardedFromId": None,
                "metadata": {}
            }
        }
        
        await ws.send(json.dumps(envelope))
        print(f"[Client B] Sent message.send to conv 1000: {envelope['payload']['content']}")
        
        # Wait for ack and created frames
        for _ in range(5):
            try:
                frame = await asyncio.wait_for(ws.recv(), timeout=4.0)
                parsed = json.loads(frame)
                print(f"[Client B] Received event type: {parsed.get('type')}, payload: {json.dumps(parsed.get('payload'))}")
            except asyncio.TimeoutError:
                break

if __name__ == "__main__":
    import sys
    cid = int(sys.argv[1]) if len(sys.argv) > 1 else 1
    msg = sys.argv[2] if len(sys.argv) > 2 else None
    asyncio.run(send_1to1_message(cid, msg))
