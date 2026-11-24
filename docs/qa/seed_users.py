import urllib.request
import json
import subprocess

def register(email, username, display_name, password):
    url = "http://127.0.0.1:8080/auth/register"
    data = json.dumps({
        "email": email,
        "username": username,
        "displayName": display_name,
        "password": password
    }).encode('utf-8')
    req = urllib.request.Request(url, data=data, headers={'Content-Type': 'application/json'})
    try:
        with urllib.request.urlopen(req) as res:
            return json.loads(res.read().decode('utf-8'))
    except Exception as e:
        print(f"Register {email} error: {e}")
        return None

u1 = register("client_b@example.com", "client_b", "Client B (Tester)", "password12345")
u2 = register("client_a@example.com", "client_a", "Client A (Phone)", "password12345")
u3 = register("client_c@example.com", "client_c", "Client C (Tester)", "password12345")
print(f"Users created: u1={u1 is not None}, u2={u2 is not None}, u3={u3 is not None}")
