from pathlib import Path
import subprocess,json
p=Path(__file__).resolve().parent;(p/'screenshots').mkdir(exist_ok=True)
adb=['C:/Users/huy/AppData/Local/Android/Sdk/platform-tools/adb.exe','-s','R58N221253X']
names=['settings_updated','edit_personal_info_top','edit_personal_info_work','privacy_options','profile_after_save','edit_personal_info_dark']
for name in names:
 data=subprocess.check_output(adb+['exec-out','run-as','vn.edu.hcmute.androidchat','cat','cache/ui14_'+name+'.png'])
 assert data.startswith(b'\x89PNG');(p/'screenshots'/(name+'.png')).write_bytes(data)
result=json.loads(subprocess.check_output(adb+['exec-out','run-as','vn.edu.hcmute.androidchat','cat','cache/ui14-result.json']))
assert result['result']=='PASS';uid=int(result['fixtureUserId'])
raw=subprocess.check_output(['docker','--context','desktop-linux','exec','android-chat-qa-postgres','psql','-U','postgres','-d','android_chat_qa','-At','-c','SELECT personal_information::text FROM users WHERE id='+str(uid)])
fields=json.loads(raw)
assert fields['livingPlace']['value']=='UI14 QA City' and fields['livingPlace']['visibility']=='FRIENDS'
assert fields['workplace']['value']=='UI14 QA Organization' and fields['occupation']['value']=='UI14 QA Role'
assert all(fields[key]['value'] for key in fields)
assert fields['gender']['value']=='OTHER' and fields['relationshipStatus']['value']=='SINGLE'
result['postgresAfterAndroidSave']='PASS';result['sevenFieldsNonEmpty']='PASS'
(p/'device-results.json').write_text(json.dumps(result,indent=2))
files=['cache/ui14_'+n+'.png' for n in names]+['cache/ui14-private-input.json','cache/ui14-result.json','cache/ui14-date-tree.txt','cache/ui14_date_dialog.png']
subprocess.run(adb+['shell','run-as','vn.edu.hcmute.androidchat','rm','-f',*files],check=True)
print('Six A71 screenshots collected; seven Android-saved fields verified in QA PostgreSQL; private test cache cleaned. Fixture:',uid)
