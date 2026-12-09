"""Tiny adb UI driver. usage: ui.py dump | ui.py tap "<text>" | ui.py start <component> | ui.py log"""
import os, re, subprocess, sys, time
sys.stdout.reconfigure(encoding="utf-8")

ADB = r"C:\Users\sarik\Downloads\Rattle\tools\android-sdk\platform-tools\adb.exe"
SER = os.environ.get("SER", "emulator-5554")


def sh(*a):
    return subprocess.run([ADB, "-s", SER, "shell", *a], capture_output=True, text=True, encoding="utf-8", errors="replace").stdout


def dump():
    sh("uiautomator", "dump", "/sdcard/ui.xml")
    return sh("cat", "/sdcard/ui.xml")


def texts(x):
    return [m for m in re.findall(r'(?:text|content-desc)="([^"]+)"', x) if m.strip()]


def tap(label):
    for _ in range(4):
        x = dump()
        for m in re.finditer(r'<node[^>]*?(?:text|content-desc)="([^"]*)"[^>]*?bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', x):
            if label.lower() in m.group(1).lower():
                cx, cy = (int(m.group(2)) + int(m.group(4))) // 2, (int(m.group(3)) + int(m.group(5))) // 2
                sh("input", "tap", str(cx), str(cy))
                time.sleep(1.5)
                return True
        sh("input", "swipe", "540", "1800", "540", "700", "300")  # scroll and retry
        time.sleep(0.8)
    print("NOT FOUND:", label)
    return False


if __name__ == "__main__":
    cmd = sys.argv[1]
    if cmd == "dump": print(" | ".join(texts(dump())))
    elif cmd == "tap": ok = tap(sys.argv[2]); print("tapped" if ok else "missing")
    elif cmd == "start": print(sh("am", "start", "-W", "-n", sys.argv[2]).strip().splitlines()[-1:])
    elif cmd == "log":
        out = subprocess.run([ADB, "-s", SER, "logcat", "-d"], capture_output=True, text=True, encoding="utf-8", errors="replace").stdout
        keep = [l for l in out.splitlines() if re.search(r"FATAL|E AndroidRuntime|System.err", l)]
        print("\n".join(keep)[-4000:] or "no errors")
