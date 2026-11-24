import urllib.request
import json
import uuid
import asyncio
import websockets
import time

def login():
    url = 'http://127.0.0.1:8080/auth/login'
    payload = json.dumps({'email': 'client_b@example.com', 'password': 'password12345'}).encode('utf-8')
    req = urllib.request.Request(url, data=payload, headers={'Content-Type': 'application/json'})
    with urllib.request.urlopen(req) as res:
        return json.loads(res.read().decode('utf-8'))['accessToken']

def upload_file(tok, filename, mime_type, content_bytes):
    boundary = '----WebKitFormBoundary' + uuid.uuid4().hex
    header = (
        f'--{boundary}\r\n'
        f'Content-Disposition: form-data; name="file"; filename="{filename}"\r\n'
        f'Content-Type: {mime_type}\r\n\r\n'
    ).encode('utf-8')
    footer = f'\r\n--{boundary}--\r\n'.encode('utf-8')
    body = header + content_bytes + footer

    url = 'http://127.0.0.1:8080/media/upload?conversationId=1'
    req = urllib.request.Request(url, data=body, headers={
        'Authorization': f'Bearer {tok}',
        'Content-Type': f'multipart/form-data; boundary={boundary}'
    })
    with urllib.request.urlopen(req) as res:
        return json.loads(res.read().decode('utf-8'))

async def send_media_messages():
    tok = login()
    print("[Client B] Logged in successfully.")

    # 1. Upload sample image (1x1 PNG)
    png_bytes = b'\x89PNG\r\n\x1a\n\x00\x00\x00\rIHDR\x00\x00\x00\x01\x00\x00\x00\x01\x08\x06\x00\x00\x00\x1f\x15c4\x00\x00\x00\nIDATx\x9cc\x00\x01\x00\x00\x05\x00\x01\r\n-\xb4\x00\x00\x00\x00IEND\xaeB`\x82'
    img_res = upload_file(tok, "photo_demo.png", "image/png", png_bytes)
    print(f"[Client B] Uploaded Image. id={img_res.get('id')}")

    # 2. Upload sample PDF
    pdf_bytes = b'%PDF-1.4\n1 0 obj<</Type/Catalog/Pages 2 0 R>>endobj\n2 0 obj<</Type/Pages/Kids[3 0 R]/Count 1>>endobj\n3 0 obj<</Type/Page/MediaBox[0 0 612 792]/Parent 2 0 R/Resources<<>>>>endobj\nxref\n0 4\n0000000000 65535 f\n0000000009 00000 n\n0000000052 00000 n\n0000000101 00000 n\ntrailer<</Size 4/Root 1 0 R>>\nstartxref\n178\n%%EOF'
    pdf_res = upload_file(tok, "document_sample.pdf", "application/pdf", pdf_bytes)
    print(f"[Client B] Uploaded PDF. id={pdf_res.get('id')}")

    # 3. Send both messages via WebSocket to conversation 1
    ws_url = "ws://127.0.0.1:8080/ws/chat"
    headers = {"Authorization": f"Bearer {tok}"}
    async with websockets.connect(ws_url, additional_headers=headers) as ws:
        # Initial presence
        await ws.recv()

        # Send Image message
        img_msg_id = str(uuid.uuid4())
        await ws.send(json.dumps({
            "type": "message.send",
            "requestId": f"req-{img_msg_id}",
            "timestamp": time.strftime("%Y-%m-%dT%H:%M:%SZ", time.gmtime()),
            "payload": {
                "conversationId": 1,
                "clientMessageId": img_msg_id,
                "type": "IMAGE",
                "content": "Hinh anh tu Client B (photo_demo.png)",
                "mediaRef": img_res["id"],
                "replyToId": None,
                "forwardedFromId": None,
                "metadata": {"fileName": "photo_demo.png", "byteSize": len(png_bytes)}
            }
        }))
        print("[Client B] Sent IMAGE message to conv 1")

        # Wait ack
        for _ in range(3):
            f = await ws.recv()
            p = json.loads(f)
            if p.get("type") in ("message.ack", "message.created"):
                print(" -> Image ACK:", p.get("type"))

        # Send File / PDF message
        pdf_msg_id = str(uuid.uuid4())
        await ws.send(json.dumps({
            "type": "message.send",
            "requestId": f"req-{pdf_msg_id}",
            "timestamp": time.strftime("%Y-%m-%dT%H:%M:%SZ", time.gmtime()),
            "payload": {
                "conversationId": 1,
                "clientMessageId": pdf_msg_id,
                "type": "FILE",
                "content": "Tai lieu PDF tu Client B (document_sample.pdf)",
                "mediaRef": pdf_res["id"],
                "replyToId": None,
                "forwardedFromId": None,
                "metadata": {"fileName": "document_sample.pdf", "byteSize": len(pdf_bytes)}
            }
        }))
        print("[Client B] Sent FILE message to conv 1")

        # Wait ack
        for _ in range(3):
            f = await ws.recv()
            p = json.loads(f)
            if p.get("type") in ("message.ack", "message.created"):
                print(" -> PDF ACK:", p.get("type"))

if __name__ == "__main__":
    asyncio.run(send_media_messages())
