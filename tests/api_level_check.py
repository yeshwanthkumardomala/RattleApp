"""Android 8 (API 26) safety check, instead of an Android 8 emulator.

Compiles Rattle+ against the API 26 android.jar. Every 'cannot find symbol' there is
an API newer than Android 8; each one must sit under an `SDK_INT >= N` guard
(within the 12 lines above it, or in the enclosing method). Exits 1 if any is unguarded.
Usage: python3 tests/api_level_check.py /path/to/android-26.jar
"""
import os, re, subprocess, sys, tempfile, glob

jar = sys.argv[1]
root = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "rattle-plus")
out = tempfile.mkdtemp()
stubs = glob.glob(os.path.join(root, "stubs", "**", "*.java"), recursive=True)
src = glob.glob(os.path.join(root, "src", "**", "*.java"), recursive=True)
subprocess.run(["javac", "-nowarn", "-encoding", "UTF-8", "--release", "8", "-cp", jar, "-d", out + "/s"] + stubs, capture_output=True)
r = subprocess.run(["javac", "-Xlint:none", "-Xmaxerrs", "1000", "-encoding", "UTF-8", "--release", "8",
                    "-cp", jar + os.pathsep + out + "/s", "-d", out + "/c"] + src, capture_output=True, text=True)
sites = sorted({(m.group(1), int(m.group(2))) for m in re.finditer(r"([^\s:]+\.java):(\d+): error:", r.stderr)})
bad = []
for f, ln in sites:
    lines = open(f, encoding="utf-8").read().split("\n")
    ctx = "\n".join(lines[max(0, ln - 13):ln])
    imp = lines[ln - 1].lstrip().startswith("import ")
    # @Override inside an anonymous class created under a guard: look further up
    wide = "\n".join(lines[max(0, ln - 25):ln])
    ok = imp or re.search(r"SDK_INT\s*>=\s*(2[7-9]|3\d)", ctx) or ("@Override" in lines[ln - 1] and re.search(r"SDK_INT\s*>=\s*(2[7-9]|3\d)", wide))
    print(("ok   " if ok else "BAD  ") + os.path.relpath(f, root) + ":" + str(ln) + "  " + lines[ln - 1].strip()[:110])
    if not ok: bad.append((f, ln))
print(f"\n{len(sites)} call sites need Android > 8; unguarded: {len(bad)}")
sys.exit(1 if bad else 0)
