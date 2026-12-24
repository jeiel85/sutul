"""Plays the game by touch on a 1080x2400 phone emulator and keeps screenshots.

python tools/play.py <debug apk> <re-signed release apk> <output folder>
What every cell holds is read back from the app's own save, so a drag that only looks right does not pass.
"""
import re, subprocess, sys, time
from pathlib import Path

DEBUG, RELEASE, OUT = sys.argv[1], sys.argv[2], Path(sys.argv[3])
PKG = "com.jeiel85.sutul.debug"; D = 2.625
OUT.mkdir(parents=True, exist_ok=True)

def adb(*a, raw=False):
    r = subprocess.run(["adb", *a], capture_output=True, check=True).stdout
    return r if raw else r.decode("utf-8", "replace")
def sh(c): return adb("shell", c)
def shot(name): (OUT / f"{name}.png").write_bytes(adb("exec-out", "screencap", "-p", raw=True)); print("shot", name, flush=True)
def save(): return sh(f"run-as {PKG} cat shared_prefs/play.xml 2>/dev/null || true")
def cells(): m = re.search(r'name="log">([^<]*)<', save()); return m[1] if m else ""
def number(): m = re.search(r'name="motif" value="(\d+)"', save()); return int(m[1]) if m else 1
def screen(tries=3):
    xml = sh("uiautomator dump /data/local/tmp/u.xml >/dev/null 2>&1; cat /data/local/tmp/u.xml 2>/dev/null; rm -f /data/local/tmp/u.xml")
    # Another app of the emulator that hangs puts its dialog over the game: it is told to wait, and the screen is read again.
    m = re.search(r'text="Wait"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', xml)
    if not m or not tries: return xml
    x0, y0, x1, y1 = map(int, m.groups()); sh(f"input tap {(x0 + x1) // 2} {(y0 + y1) // 2}"); time.sleep(1)
    return screen(tries - 1)
def drag(a, b, ms=260): sh(f"input swipe {int(a[0])} {int(a[1])} {int(b[0])} {int(b[1])} {ms}"); time.sleep(.5)
def tap(p): sh(f"input tap {int(p[0])} {int(p[1])}"); time.sleep(.7)
def check(ok, what):
    print("ok" if ok else "FAILED", what, flush=True)
    if not ok: shot("failed"); raise SystemExit(what)
BULB = "한 칸 알려 주기"; W = 1080; bar, gap = 60 * D, 20 * D; top, low = 128, 63
def measure(xml):
    """Where things are is taken from the game's own screen: the bars of the emulator are not always there, and then everything lies a little lower."""
    global top, low, H, bulb, again, mode
    b = re.search(rf'content-desc="{BULB}"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', xml); t = re.search(r'text="\d+번째 [^"]*"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', xml)
    if b and t and abs((int(b[1]) + int(b[3])) / 2 - (W - 40 * D)) < 4:
        low = round(2400 - 30 * D - (int(b[2]) + int(b[4])) / 2); top = round((int(t[2]) + int(t[4])) / 2 - 30 * D)
    H = 2400 - top - low; bulb = (W - 16 * D - 24 * D, 2400 - low - 30 * D); again = (bulb[0] - 48 * D, bulb[1])
    mode = (16 * D + 24 * D, bulb[1])
    print("bars", top, low, flush=True)
def start(motif=None):
    sh(f"am force-stop {PKG}")
    if motif:
        xml = f'<?xml version="1.0" encoding="utf-8" standalone="yes" ?><map><int name="motif" value="{motif}" /></map>'
        subprocess.run(["adb", "shell", f"run-as {PKG} sh -c 'mkdir -p shared_prefs; cat > shared_prefs/play.xml'"], input=xml.encode(), check=True)
    sh(f"am start -W -n {PKG}/com.jeiel85.sutul.ui.MainActivity"); began = time.time()
    while "번째 수틀" not in screen():
        if time.time() - began > 40: check(False, "the game came up")
    time.sleep(1); measure(screen())

adb("install", "-r", DEBUG)
sh("settings put global hide_error_dialogs 1")  # dialogs about other apps of the emulator would cover the game
sh("cmd overlay enable com.android.internal.systemui.navbar.gestural || true"); time.sleep(3)
start()

def cell(i, size=5):
    """Where cell [i] is: the same arithmetic as the screen's, for the first motifs of 5 by 5."""
    band = (size + 1) // 2 * .56; whole = size + band; y0, y1 = bar + gap / 2, H - 210 * D
    c = min((1080 - 2 * gap) / whole, (y1 - y0) / whole, 72 * D)
    return 540 - whole * c / 2 + (band + i % size + .5) * c, top + (y0 + y1) / 2 - whole * c / 2 + (band + i // size + .5) * c
none = "0" * 25

shot("1-start")
tap(cell(0)); check(cells() == "1" + none[1:], "a tap stitched a cell")
tap(cell(0)); check(cells() == none, "another tap took the stitch out")
tap(mode); tap(cell(7)); check(cells() == none[:7] + "2" + none[8:], "with the other tool a tap marked a cell as empty")
tap(cell(7)); check(cells() == none, "and another tap took the mark away"); tap(mode)
drag(cell(5), cell(9), 700); check(cells() == none[:5] + "11111" + none[10:], "a drag stitched a whole row")
tap(mode); tap(cell(12)); tap(mode)
drag(cell(2), cell(22), 700); check(cells() == "00100" + "11111" + "00200" + "00100" + "00100", "a drag down a column stitched the empty cells and left the stitched and the marked ones")
drag(cell(9), cell(5), 700); check(cells() == "00100" + "00000" + "00200" + "00100" + "00100", "a drag that began on a stitch took the row out again")
shot("2-stitching"); before = cells(); start(); check(cells() == before, "the stitches are still there after a restart")
tap(again); check(cells() == before, "one tap on undo-all only asks"); tap(again); check(cells() == none, "a second tap undid everything")
for _ in range(40):
    if "다음 수틀로" in screen(): break
    tap(bulb)  # never a tap more: the button to the next hoop comes up under the bulb
check("다음 수틀로" in screen(), "help stitched the whole first motif")
right = cells(); time.sleep(3); shot("3-done")
# Now the same motif again from the start, by taps alone.
start(1)
for i, k in enumerate(right):
    if k == "1": tap(cell(i))
check(cells() == right and "다음 수틀로" in screen(), f"the first motif was stitched by {right.count('1')} taps")
tap((540, 2400 - low - 24 * D - 28 * D)); time.sleep(1.5); check(number() == 2, "the next hoop came")

for k in (2, 7, 11, 14, 17):
    start(k)
    for _ in range(12): tap(bulb)
    shot(f"motif-{k:02d}")
while "다음 수틀로" not in screen(): tap(bulb)
time.sleep(4); shot("motif-17-done")
start(14); tap((1080 - 8 * D - 24 * D, top + 30 * D)); time.sleep(6); shot("4-album")
for size in ("2400x1080", "1080x420", "420x1080"):  # a phone on its side, and a sliver of a split screen both ways
    sh(f"wm size {size}"); time.sleep(3); start(21); shot(f"size-{size}")
    w, h = map(int, size.split("x"))
    for x, y in ((.3, .6), (.7, .8), (.5, .5)): drag((x * w, y * h), (.3 * w, .4 * h))
sh("wm size reset"); time.sleep(3); start(23)
print(sh(f"monkey -p {PKG} -s 7 --throttle 15 --pct-touch 45 --pct-motion 45 --pct-rotation 5 --pct-syskeys 0 --pct-appswitch 5 --ignore-security-exceptions 3000 2>&1 | tail -3"))
# Other apps on the emulator crash too, so keep every trace but judge only by this game's.
crashes = adb("logcat", "-b", "crash", "-d"); (OUT / "crashes.txt").write_text(crashes, "utf-8")
check(f"Process: {PKG}" not in crashes and f">>> {PKG} <<<" not in crashes, "the game never crashed"); print(adb("logcat", "-d", "-s", "Sutul:W")[-300:])
adb("install", "-r", RELEASE); sh("am start -W -n com.jeiel85.sutul/.ui.MainActivity"); time.sleep(4)
check("com.jeiel85.sutul/" in sh("dumpsys activity activities | grep topResumed"), "the shrunk release build runs"); shot("5-release")
