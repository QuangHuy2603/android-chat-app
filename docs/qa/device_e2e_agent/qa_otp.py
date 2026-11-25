"""QA-only numeric OTP input; never print values."""
import qa_ui,time,re

def code_node():
 x=qa_ui.dump()
 return next(n for n in x.iter("node") if n.get("class")=="android.widget.EditText" and any("Mã xác minh gồm" in c.get("text","") for c in n.iter("node")))

def enter(code):
 for attempt in range(3):
  n=code_node();b=list(map(int,re.findall(r"\d+",n.get("bounds"))))
  if b==[0,0,0,0]:
   qa_ui.shell("input","swipe",800,1900,800,900,500);continue
  qa_ui.shell("input","tap",(b[0]+b[2])//2,(b[1]+b[3])//2);time.sleep(.8)
  qa_ui.shell("input","keyevent",123)
  for i in range(8):qa_ui.shell("input","keyevent",67)
  for digit in code:
   qa_ui.shell("input","keyevent",7+int(digit));time.sleep(.15)
  if "mInputShown=true" in qa_ui.shell("dumpsys","input_method"):qa_ui.shell("input","keyevent",4)
  if code_node().get("text")==code:return
 raise RuntimeError("OTP field integrity check failed; no submit")

def submit(code):
 enter(code);qa_ui.tap_label("Xác minh số điện thoại")
 x=qa_ui.dump()
 return [re.sub(r"\b\d{6}\b","[OTP REDACTED]",n.get("text","")) for n in x.iter("node") if n.get("text") and "thử nghiệm" not in n.get("text","")]
