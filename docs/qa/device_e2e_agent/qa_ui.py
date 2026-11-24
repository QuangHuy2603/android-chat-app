import subprocess,xml.etree.ElementTree as E,re,sys,time
from pathlib import Path
sys.stdout.reconfigure(encoding='utf-8')
ADB=r"C:\Users\huy\AppData\Local\Android\Sdk\platform-tools\adb.exe"
ROOT=Path(__file__).parent

def shell(*args):return subprocess.run([ADB,"shell",*map(str,args)],capture_output=True,text=True,encoding="utf-8",errors="replace",check=True).stdout

def dump():
 name="/sdcard/qa6b_live.xml"
 out=shell("uiautomator","dump",name)
 if "dumped" not in out:raise RuntimeError("No fresh hierarchy: "+out)
 subprocess.run([ADB,"pull",name,str(ROOT/"private_work/current.xml")],capture_output=True,check=True)
 return E.parse(ROOT/"private_work/current.xml")

def tap_label(label):
 x=dump();nodes=[n for n in x.iter("node") if n.get("text")==label or n.get("content-desc")==label]
 nodes=[n for n in nodes if n.get("bounds")!="[0,0][0,0]"]
 if not nodes:raise RuntimeError("Visible label missing: "+label)
 b=list(map(int,re.findall(r"\d+",nodes[-1].get("bounds"))));shell("input","tap",(b[0]+b[2])//2,(b[1]+b[3])//2)

def fill(index,text):
 x=dump();nodes=[n for n in x.iter("node") if n.get("class")=="android.widget.EditText" and n.get("package")=="vn.edu.hcmute.androidchat"]
 n=nodes[index];b=list(map(int,re.findall(r"\d+",n.get("bounds"))));old=n.get("text","")
 if b==[0,0,0,0]:raise RuntimeError("EditText is outside visible bounds; scroll before fill")
 shell("input","tap",(b[0]+b[2])//2,(b[1]+b[3])//2);time.sleep(.6);shell("input","keyevent",123)
 if old:shell("input","keyevent",*([67]*len(old)))
 shell("input","text",text);time.sleep(.3)
 if 'mInputShown=true' in shell('dumpsys','input_method'):shell('input','keyevent',4)

def capture(name):
 shell("screencap","-p","/sdcard/qa6b_capture.png")
 subprocess.run([ADB,"pull","/sdcard/qa6b_capture.png",str(ROOT/"screenshots"/name)],capture_output=True,check=True)

if __name__=="__main__":
 if sys.argv[1]=="tap":tap_label(sys.argv[2])
 elif sys.argv[1]=="capture":capture(sys.argv[2])
 elif sys.argv[1]=="dump":
  x=dump()
  for n in x.iter("node"):
   if n.get("package")=="vn.edu.hcmute.androidchat" and n.get("password")!="true" and (n.get("text") or n.get("content-desc")):print(n.get("text"),n.get("content-desc"),n.get("bounds"))



