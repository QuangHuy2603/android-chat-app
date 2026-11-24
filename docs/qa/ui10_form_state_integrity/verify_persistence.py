"""Read-only PostgreSQL QA + stored avatar integrity, no credentials printed."""
import json,subprocess,hashlib,urllib.request
from pathlib import Path
ROOT=Path(__file__).resolve().parent
result=json.loads((ROOT/"device-results.json").read_text())
uid=int(result["fixtureUserId"]);gid=int(result["groupId"])
assert uid>26 and gid>0
sql=f"""SELECT json_build_object(
'profile',(SELECT json_build_object('id',id,'displayName',display_name,'bio',bio,'avatarUrl',avatar_url) FROM users WHERE id={uid}),
'conversation',(SELECT json_build_object('id',id,'type',type,'name',name,'createdBy',created_by) FROM conversations WHERE id={gid}),
'activeMembers',(SELECT json_agg(json_build_object('userId',user_id,'role',role) ORDER BY user_id) FROM conversation_members WHERE conversation_id={gid} AND status='ACTIVE'),
'sameNameGroupCount',(SELECT count(*) FROM conversations WHERE created_by={uid} AND name=(SELECT name FROM conversations WHERE id={gid})),
'unsubmittedDraftGroups',(SELECT count(*) FROM conversations WHERE created_by={uid} AND name IN ('UI10 discard draft','UI10 logout draft'))
);"""
p=subprocess.run(["docker","exec","android-chat-qa-postgres","psql","-U","postgres","-d","android_chat_qa","-At","-v","ON_ERROR_STOP=1","-c",sql],capture_output=True,check=True)
rows=json.loads(p.stdout)
assert rows["profile"]["avatarUrl"]==result["avatarUrl"]
assert rows["conversation"]["name"]==result["groupCommittedName"] and rows["conversation"]["createdBy"]==uid
assert rows["sameNameGroupCount"]==1 and rows["unsubmittedDraftGroups"]==0
private=Path.home()/"AppData/Local/AndroidChatQA/manual-demo-accounts/ui10-fixtures.json"
accounts=json.loads(private.read_text())["accounts"]
assert {x["userId"] for x in accounts}=={x["userId"] for x in rows["activeMembers"]}
with urllib.request.urlopen("http://127.0.0.1:18080"+result["avatarUrl"],timeout=15) as response:data=response.read()
sha=hashlib.sha256(data).hexdigest();assert sha==result["avatarUploadSha256"]
rows.update(database="android_chat_qa",port=55484,avatarDownloadSha256=sha,avatarIntegrityPass=True,status="PASS")
(ROOT/"postgres-persistence.json").write_text(json.dumps(rows,indent=2))
print("PostgreSQL QA PASS: saved avatar/hash, exactly one committed group, three active fixture members, zero unsubmitted draft groups")
