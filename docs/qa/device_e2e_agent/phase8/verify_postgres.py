"""Read only exact QA container/database and four media IDs from device results."""
import subprocess,os,json,hashlib
from pathlib import Path
OUT=Path(__file__).resolve().parent/'evidence'
records=json.loads((OUT/'media-results.json').read_text())
assert len(records)==4 and all(r['pass'] for r in records)
ids=','.join(str(int(r['mediaId'])) for r in records)
sql=f"SELECT COALESCE(json_agg(x),'[]'::json) FROM (SELECT m.id,m.owner_id,m.conversation_id,m.file_name,m.mime_type,m.byte_size,m.upload_state,m.storage_key,msg.id AS message_id,msg.sender_id,msg.type,msg.media_ref,msg.metadata FROM media_objects m JOIN messages msg ON msg.media_ref=m.id WHERE m.id IN ({ids}) ORDER BY msg.id) x;"
run=subprocess.run(['docker','exec','android-chat-qa-postgres','psql','-U','postgres','-d','android_chat_qa','-At','-v','ON_ERROR_STOP=1','-c',sql],capture_output=True,encoding='utf-8',check=True)
rows=json.loads(run.stdout)
storage=(Path(os.environ['LOCALAPPDATA'])/'Temp/android-chat-qa-postgres/media').resolve()
for row in rows:
    path=(storage/row['storage_key']).resolve()
    assert path.is_relative_to(storage) and path.is_file()
    row['storageSha256']=hashlib.sha256(path.read_bytes()).hexdigest()
    record=next(r for r in records if r['mediaId']==row['id'])
    row['verified']=(row['owner_id']==11 and row['conversation_id']==6 and row['sender_id']==11
        and row['message_id']==record['messageId'] and row['upload_state']=='READY'
        and row['file_name']==record['name'] and row['mime_type']==record['mimeType']
        and row['byte_size']==record['bytes'] and row['storageSha256']==record['sha256']
        and row['metadata']['fileName']==record['name'] and row['metadata']['mimeType']==record['mimeType']
        and row['metadata']['byteSize']==record['bytes'])
assert len(rows)==4 and all(r['verified'] for r in rows)
(OUT/'postgres-storage.json').write_text(json.dumps(rows,indent=2),encoding='utf-8')
print('PostgreSQL QA rows + message metadata + storage SHA256 PASS:',len(rows))
