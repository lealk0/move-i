"""Exercise the system picker against synthetic clips and empty fixtures in an ephemeral Android emulator."""
import base64
import json
from pathlib import Path
import re
import subprocess
import time
import xml.etree.ElementTree as ET

def adb(*args):
    return subprocess.check_output(["adb",*args],text=True).strip()

def screen():
    adb("shell","uiautomator","dump","/sdcard/check.xml")
    return ET.fromstring(adb("exec-out","cat","/sdcard/check.xml"))

def find(pattern, click=False, attempts=3):
    for _ in range(attempts):
        time.sleep(1)
        nodes=screen()
        for node in nodes.iter("node"):
            for attr in ("text","content-desc"):
                if re.fullmatch(pattern,node.get(attr,""),re.I):
                    if click:
                        a,b,c,d=map(int,re.findall(r"\d+",node.get("bounds")))
                        adb("shell","input","tap",str((a+c)//2),str((b+d)//2))
                    return True
    print([n.get("text") or n.get("content-desc") for n in nodes.iter("node") if n.get("text") or n.get("content-desc")])
    return False

def tap(pattern):
    assert find(pattern,True), pattern

def capture(name):
    with open(name+".png","wb") as f:
        subprocess.run(["adb","exec-out","screencap","-p"],stdout=f,check=True)

adb("shell","settings","put","system","user_rotation","0")
adb("shell","mkdir","-p","/sdcard/MoveTest/Orion/Season_2")
adb("shell","touch","/sdcard/MoveTest/Orion/Season_2/05.mkv","/sdcard/MoveTest/Luna.2020.1080p.mp4","/sdcard/MoveTest/ignore.txt")
for n,clip in zip((10,2,1),json.loads(Path("tools/frames.json").read_text())):
    Path("fixture.mp4").write_bytes(base64.b64decode(clip))
    adb("push","fixture.mp4",f"/sdcard/MoveTest/Orion/S1 EP{n}.mp4")
time.sleep(2)
tap("Files")
assert find("Local files")
tap("Connect TMDB")
assert find("Integrations · TMDB")
assert find("Optional · Disconnected")
adb("shell","input","keyevent","4")
capture("library")
tap("Add folder")
if not find("MoveTest|Files on sdk_gphone.*|Files on Pixel.*",attempts=4):
    tap("Show roots|Open navigation drawer|Show navigation drawer")
    tap("sdk_gphone.*|Android SDK built for.*|Pixel 5|Internal storage|Android SDK.*")
time.sleep(2)
for _ in range(4):
    if find("MoveTest",True,1):
        break
    adb("shell","input","swipe","540","1750","540","750","400")
else:
    raise AssertionError("MoveTest missing")
tap("Use this folder")
tap("Allow")
assert find("Files · 5",attempts=5)
assert find("(?s).*Luna.*")
capture("index")
tap("(?s).*Luna.*")
assert find("Connect TMDB")
assert find("Edit metadata")
capture("file-menu")
tap("Edit metadata")
assert find("Save")
tap("Save")
assert find("Details saved")
adb("shell","input","keyevent","4")
adb("shell","am","force-stop","io.movei")
adb("shell","am","start","-W","-n","io.movei/.MainActivity")
assert find("Your library",attempts=6)
tap("Series")
tap("(?s).*Orion.*")
assert find("Season 1")
capture("episodes")
assert find("(?s).*Frame · S1 EP2.mp4.*",attempts=6)
capture("episodes")
rows=[m.group(1) for node in screen().iter("node")
      if (m:=re.search(r"Episode (\d+)\b",node.get("text","")))]
assert rows==["1","2","10"],rows
images=adb("shell","run-as","io.movei","ls","cache/frames").split()
assert len({adb("shell","run-as","io.movei","sha256sum","cache/frames/"+f).split()[0] for f in images})>=3
tap("Season 2")
assert find("(?s).*Episode 5.*")
tap("Files")
assert find("Files · 5")
tap("Rescan")
assert find("Files · 5")
tap("Forget")
tap("Forget")
assert find("Add folder")
assert not find("Files · 5",attempts=1)
adb("shell","test","-f","/sdcard/MoveTest/Orion/Season_2/05.mkv")
