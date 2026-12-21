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
    for attempt in range(3):
        try:
            adb("shell","uiautomator","dump","/sdcard/check.xml")
            break
        except subprocess.CalledProcessError as error:
            print(error.output, flush=True)
            if attempt==2: raise
            subprocess.run(["adb","wait-for-device"],check=True,timeout=40)
            time.sleep(3)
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
adb("shell","mkdir","-p","/sdcard/MoveTest/Tide")
adb("push","fixture.mp4","/sdcard/MoveTest/Tide/S1 EP1.mp4")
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
assert find("Files · 6",attempts=5)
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
# Seed only the disposable emulator's offline catalog. Use the demo artwork
# and synthetic plots, never a personal credential or network connection.
import sqlite3
import tempfile
def app_read(name):
    return subprocess.check_output(["adb","exec-out","run-as","io.movei","cat",name])
def app_write(name,content):
    subprocess.run(["adb","shell","-T","run-as","io.movei","dd","of="+name,"bs=65536"],input=content,check=True)

db="databases/move-i.db"
with tempfile.TemporaryDirectory() as folder:
    dest=Path(folder)/"move-i.db"
    dest.write_bytes(app_read(db))
    if "move-i.db-wal" in adb("shell","run-as","io.movei","ls","databases").split():
        Path(str(dest)+"-wal").write_bytes(app_read(db+"-wal"))
    cx=sqlite3.connect(dest)
    adb("shell","run-as","io.movei","mkdir","-p","files/art")
    logo=Path(folder)/"logo.png"
    subprocess.run(["java","-Djava.awt.headless=true","tools/PreviewLogo.java",str(logo)],check=True)
    app_write("files/art/logo.png",logo.read_bytes())
    for n in [0,1]:
        name=f"art{n}.webp"
        app_write("files/art/"+name,Path("app/src/main/res/drawable-nodpi",name).read_bytes())
    for root,doc,path,title,season,episodes in cx.execute("SELECT root,docId,path,title,season,episodes FROM videos WHERE season IS NOT NULL").fetchall():
        n=int(episodes)
        water=title=="Tide"
        pic="art1.webp" if water else "art0.webp"
        plot="A diver follows a mysterious call beneath the ice." if water else "When a second moon appears, a stranded crew follows a signal across a silent planet."
        ep={1:("First light beyond the eastern horizon","A signal breaks the silence. Vega and the crew follow its trail into the mountains."),2:("The ridge","Vega climbs beyond the last beacon."),10:("Home","The crew faces a final choice.")}.get(n,("Echo","A new path opens."))
        payload=dict(title=title if water else "Orion and the Last Light of the Silent Planet",tv=True,year=2025,season=season,poster=pic,logo="" if water else "logo.png",background=pic,genres="Adventure",summary=plot,
                     episodes=[dict(number=n,title=ep[0],summary=ep[1],minutes=22+n)])
        cx.execute("INSERT OR REPLACE INTO metadata(root,docId,sourcePath,language,manual,payload) VALUES(?,?,?,?,?,?)",(root,doc,path,"en-US",1,json.dumps(payload)))
    cx.commit()
    cx.execute("PRAGMA wal_checkpoint(TRUNCATE)").fetchall()
    cx.close()
    adb("shell","run-as","io.movei","rm","-f",db+"-wal",db+"-shm")
    app_write(db,dest.read_bytes())
adb("shell","am","start","-W","-n","io.movei/.MainActivity")
time.sleep(5)
capture("startup")
assert find("Your library",attempts=6)
tap("Series")
assert find("(?s).*second moon.*")
capture("hero")
tap("Add to My list")
assert find("Remove from My list")
tap("Details")
assert find("Edit details & TMDB")
capture("sheet")
adb("shell","input","keyevent","4")
tap("My list")
assert find("(?s).*Orion.*")
capture("saved")
tap("Movies")
assert find("(?s).*Luna.*")
tap("Search")
tap("Title, episode, year or genre")
adb("shell","input","text","ridge")
adb("shell","input","keyevent","4")
assert find("(?s).*Orion.*")
assert not find("(?s).*Tide.*",attempts=1)
capture("search")
tap("Series")
assert find("(?s).*second moon.*")
adb("shell","input","swipe","890","810","110","810","300")
assert find("(?s).*diver follows.*")
capture("other")
tap("Episodes")
assert find("Season 1")
adb("shell","input","keyevent","4")
assert find("(?s).*diver follows.*")
adb("shell","input","swipe","110","810","900","810","300")
assert find("(?s).*second moon.*")
adb("shell","settings","put","system","user_rotation","1")
time.sleep(4)
assert find(r"(?s).*2025\s+·\s+4 episodes.*")
capture("wide")
tap("(?s).*Tide.*")
assert find("(?s).*diver follows.*")
assert find(r"(?s).*2025\s+·\s+1 episode.*")
capture("preview")
tap("(?s).*Orion.*")
assert find("(?s).*second moon.*")
assert find("Episodes")
assert find("(?s).*second moon.*")
assert find("Files")
tap("Episodes")
assert find("Season 1")
assert find("(?s).*signal breaks.*")
capture("episodes-wide")
tap("Details")
assert find("(?s).*second moon.*")
capture("details-wide")
tap("Related")
assert find("(?s).*Tide.*")
capture("related")
tap("(?s).*Tide.*")
assert find("Season 1")
adb("shell","input","keyevent","4")
assert find("(?s).*Orion.*")
tap("Episodes")
assert find("Season 1")
tap("Season 1")
assert find("Season 2")
capture("seasons")
tap("Season 2")
assert find("(?s).*Episode 5.*")
tap("Season 2")
tap("Season 1")
adb("shell","settings","put","system","user_rotation","0")
time.sleep(4)
assert find("Season 1")
capture("episodes")
assert find("(?s).*Frame · S1 EP2.mp4.*",attempts=6)
capture("episodes")
assert find("(?s).*signal breaks.*")
rows=[m.group(1) for node in screen().iter("node")
      if (m:=re.search(r"Episode (\d+)\b",node.get("text","")))]
assert rows==["1","2","10"],rows
images=adb("shell","run-as","io.movei","ls","cache/frames").split()
assert len({adb("shell","run-as","io.movei","sha256sum","cache/frames/"+f).split()[0] for f in images})>=3
tap("(?s).*signal breaks.*")
assert find("Mark watched")
tap("Mark watched")
assert find("Mark unwatched")
capture("chapter")
adb("shell","input","keyevent","4")
tap("Details")
assert find("(?s).*second moon.*")
capture("details")
tap("Episodes")
tap("Season 1")
tap("Season 2")
assert find("(?s).*Episode 5.*")
tap("Files")
assert find("Files · 6")
tap("Rescan")
assert find("Files · 6")
tap("Forget")
tap("Forget")
assert find("Add folder")
assert not find("Files · 6",attempts=1)
adb("shell","test","-f","/sdcard/MoveTest/Orion/Season_2/05.mkv")
