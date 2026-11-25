"""Real process-stop/relaunch preference verification; restores owner-confirmed SYSTEM in finally.

Uses production AuthAppSettingsStore API through test instrumentation, never edits app data files.
"""
import os,subprocess,json,time
from pathlib import Path
ROOT=Path(__file__).resolve().parent
ADB=str(Path(os.environ['LOCALAPPDATA'])/'Android/Sdk/platform-tools/adb.exe')
def adb(*args):return subprocess.run([ADB,'-s','R58N221253X',*args],capture_output=True,timeout=60)
def probe(expected,set_value=None):
    args=['shell','am','instrument','-w','-e','expectedTheme',expected]
    if set_value:args+=['-e','setTheme',set_value]
    args+=['-e','class','vn.edu.hcmute.androidchat.ThemeColdStartProbeTest',
           'vn.edu.hcmute.androidchat.test/androidx.test.runner.AndroidJUnitRunner']
    result=adb(*args);text=(result.stdout+result.stderr).decode('utf-8',errors='replace')
    tag=('set_' if set_value else 'verify_')+expected.lower()
    (ROOT/(tag+'.txt')).write_text(text,encoding='utf-8')
    assert 'OK (1 test)' in text,'Cold-start probe failed; see non-secret evidence'
rows=[]
try:
    for choice in ['DARK','LIGHT']:
        probe(choice,choice)
        result=adb('shell','am','force-stop','vn.edu.hcmute.androidchat');assert result.returncode==0
        result=adb('shell','am','start','-n','vn.edu.hcmute.androidchat/.MainActivity');assert result.returncode==0
        probe(choice)
        result=adb('exec-out','run-as','vn.edu.hcmute.androidchat','cat','cache/cold_start_'+choice.lower()+'.png')
        assert result.stdout.startswith(b'\x89PNG')
        (ROOT/'screenshots'/('cold_start_'+choice.lower()+'.png')).write_bytes(result.stdout)
        rows.append({'choice':choice,'forceStoppedAndRelaunched':True,'storedPreferenceAndRootColor':'PASS','sessionAndLanguage':'PRESERVED'})
        print('COLD_START_PASS',choice,flush=True)
finally:
    probe('SYSTEM','SYSTEM')
    (ROOT/'cold-start-results.json').write_text(json.dumps({'results':rows,'ownerConfirmedOriginal':'SYSTEM','restored':'SYSTEM'},indent=2),encoding='utf-8')
    adb('shell','am','start','-n','vn.edu.hcmute.androidchat/.MainActivity')
    print('Restored owner preference SYSTEM',flush=True)
