"""
Recreate work/patch_v261 (decoded v2.6.0 + v2.6.1 fixes) from Rattle_v2.6.0.apk, so v2.7 can be built on any machine.
usage: python -I make_base.py <path/to/Rattle_v2.6.0.apk>
Needs: tools/apktool.jar and a JDK 17+ (java on PATH or tools/jdk).
"""
import glob, os, re, shutil, subprocess, sys

HERE = os.path.dirname(os.path.abspath(__file__))
R = os.environ.get("RATTLE_HOME", os.path.dirname(HERE))
apk = sys.argv[1]
out = os.environ.get("RATTLE_BASE", os.path.join(HERE, "patch_v261"))
java = os.environ.get("RATTLE_JAVA") or next((p for p in glob.glob(os.path.join(R, "tools", "jdk", "*", "bin", "java*")) if p.endswith(("java", "java.exe"))), "java")
shutil.rmtree(out, ignore_errors=True)
subprocess.check_call([java, "-jar", os.environ.get("RATTLE_APKTOOL", os.path.join(R, "tools", "apktool.jar")), "d", "-f", apk, "-o", out])


def rw(p, f):
    s = open(p, encoding="utf-8").read(); n = f(s); assert n != s, p
    open(p, "w", encoding="utf-8", newline="\n").write(n); print("patched", os.path.relpath(p, out))


# 1. migration 3->4 must not drop DayZero/Trace/journal tables
rw(glob.glob(os.path.join(out, "smali*", "com", "rattle", "app", "data", "local", "DatabaseMigrations$MIGRATION_3_4$1.smali"))[0],
   lambda s: re.sub(r'const-string v0, "DROP TABLE IF EXISTS (\w+)"\s*\n(\s*\.line \d+\s*\n)*\s*invoke-interface \{p1, v0\}, LC1/a;->l\(Ljava/lang/String;\)V',
                    r"# RATTLE-PATCH: kept table \1 (was DROP TABLE, caused data loss)", s))

# 2. bank SMS parser ignores senders that are personal phone numbers
SIG = "invoke-static {v1, v2}, Lkotlin/jvm/internal/j;->e(Ljava/lang/Object;Ljava/lang/String;)V"
def sms(s):
    i = s.index(".method public final parse(Ljava/lang/String;Ljava/lang/String;)"); j = s.index(SIG, i) + len(SIG)
    return s[:j] + """

    # RATTLE-PATCH: personal phone numbers are not bank senders
    const-string v2, "^[+]?[0-9 ()-]{7,20}$"
    invoke-virtual {v1, v2}, Ljava/lang/String;->matches(Ljava/lang/String;)Z
    move-result v2
    if-eqz v2, :rattle_sender_ok
    const/4 v2, 0x0
    return-object v2
    :rattle_sender_ok
""" + s[j:]
rw(glob.glob(os.path.join(out, "smali*", "com", "rattle", "app", "util", "BankSmsParser.smali"))[0], sms)

# 3. FLAG_SECURE from the first frame
SUP = "invoke-super {p0, p1}, Landroidx/fragment/app/FragmentActivity;->onCreate(Landroid/os/Bundle;)V"
def sec(s):
    i = s.index(".method public final onCreate"); j = s.index(SUP, i) + len(SUP)
    return s[:j] + """

    # RATTLE-PATCH: block screenshots/recents preview of financial data
    invoke-virtual {p0}, Landroid/app/Activity;->getWindow()Landroid/view/Window;
    move-result-object v0
    const/16 v1, 0x2000
    invoke-virtual {v0, v1, v1}, Landroid/view/Window;->setFlags(II)V
""" + s[j:]
rw(glob.glob(os.path.join(out, "smali*", "com", "rattle", "app", "MainActivity.smali"))[0], sec)

# 4. no adb/cloud backup of the ledger; version 2.6.1
rw(os.path.join(out, "AndroidManifest.xml"), lambda s: s.replace('android:allowBackup="true"', 'android:allowBackup="false" android:fullBackupContent="false"'))
rw(os.path.join(out, "apktool.yml"), lambda s: s.replace("versionCode: 8", "versionCode: 9").replace("versionName: 2.6.0", "versionName: 2.6.1"))
print("base ready:", out)
