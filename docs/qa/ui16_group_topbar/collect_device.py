from pathlib import Path
import subprocess,json
p=Path(__file__).resolve().parent;(p/'screenshots').mkdir(exist_ok=True)
adb=['C:/Users/huy/AppData/Local/Android/Sdk/platform-tools/adb.exe','-s','R58N221253X']
names=['group_topbar_light','group_topbar_dark','group_info_from_title','group_info_from_menu','direct_topbar_regression']
for name in names:
 data=subprocess.check_output(adb+['exec-out','run-as','vn.edu.hcmute.androidchat','cat','cache/ui16_'+name+'.png'])
 assert data.startswith(b'\x89PNG');(p/'screenshots'/(name+'.png')).write_bytes(data)
result=json.loads(subprocess.check_output(adb+['exec-out','run-as','vn.edu.hcmute.androidchat','cat','cache/ui16-results.json']))
assert result['result']=='PASS' and result['membershipUnchanged'] and result['messageCountUnchanged'] and result['conversationCountUnchanged']
(p/'device-results.json').write_text(json.dumps(result,indent=2))
subprocess.run(adb+['shell','run-as','vn.edu.hcmute.androidchat','rm','-f','cache/ui16-private-input.json','cache/ui16-results.json',*[f'cache/ui16_{n}.png' for n in names]],check=True)
print('Five native A71 screenshots collected; no-mutation flags PASS; test-only cache cleaned')
