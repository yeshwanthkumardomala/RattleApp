"""
Build Rattle v2.7.0 from the decoded v2.6.0(+2.6.1 fixes) apktool project.
usage: python -I integrate.py <full|play> [--keep-x86]
Output: Rattle/output/Rattle_v2.7.0_<flavor>.apk (debug-signed, zipaligned)
"""
import json, os, re, shutil, subprocess, sys, zipfile

R = r"C:\Users\sarik\Downloads\Rattle"
W = os.path.join(R, "work")
SRC = os.path.join(W, "patch_v261")
JAVA = os.path.join(R, r"tools\jdk\jdk-21.0.13.1+2\bin\java.exe")
APKTOOL = os.path.join(R, r"tools\apktool.jar")
SIGNER = os.path.join(R, r"tools\signer.jar")
DEX = os.path.join(W, r"ext\out\dex\classes.dex")
EXTRA = os.path.join(W, "ext", "res_add")
flavor = sys.argv[1]
BASE = flavor == "base"
VERSION_CODE, VERSION_NAME = (10, "2.6.2") if BASE else (15, "2.7.4")
if BASE: DEX = os.path.join(W, r"ext_base\out\dex\classes.dex")
keep_x86 = "--keep-x86" in sys.argv
B = os.path.join(W, "build_" + flavor)


def rd(p):
    return open(p, encoding="utf-8").read()


def wr(p, s):
    os.makedirs(os.path.dirname(p), exist_ok=True)
    open(p, "w", encoding="utf-8", newline="\n").write(s)


def sub_once(p, old, new):
    s = rd(p)
    assert s.count(old) >= 1, (p, old[:80])
    wr(p, s.replace(old, new, 1))


def method_insert_after(p, method_sig, anchor, code):
    s = rd(p)
    i = s.index(method_sig)
    j = s.index(anchor, i) + len(anchor)
    wr(p, s[:j] + "\n" + code + "\n" + s[j:])


def replace_method_body(p, method_sig, body):
    s = rd(p)
    i = s.index(method_sig)
    j = s.index(".end method", i)
    wr(p, s[:i] + method_sig + "\n" + body + "\n" + s[j:])


shutil.rmtree(B, ignore_errors=True)
shutil.copytree(SRC, B)
# separate app id so v2.7 installs next to the old Rattle (different signing key); classes keep com.rattle.app.*
NEW_PKG = "com.dyk.rattle" if flavor == "full" else None
if NEW_PKG:
    m = os.path.join(B, "AndroidManifest.xml"); t = open(m, encoding="utf-8").read()
    assert 'android:name=".' not in t  # every component name is absolute, so only the app id changes
    assert t.count('package="com.rattle.app"') == 1
    t = t.replace('package="com.rattle.app"', 'package="%s"' % NEW_PKG)
    for old in ("com.rattle.app.fileprovider", "com.rattle.app.androidx-startup", "com.rattle.app.mlkitinitprovider", "com.rattle.app.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION"):
        t = t.replace(old, NEW_PKG + old[len("com.rattle.app"):])
    open(m, "w", encoding="utf-8", newline="\n").write(t)
    for xf in os.listdir(os.path.join(B, "res", "xml")):
        xp = os.path.join(B, "res", "xml", xf); t = open(xp, encoding="utf-8").read()
        if 'targetPackage="com.rattle.app"' in t: open(xp, "w", encoding="utf-8", newline="\n").write(t.replace('targetPackage="com.rattle.app"', 'targetPackage="%s"' % NEW_PKG))
# offline wake word: LiteRT runtime + openWakeWord models (full build only)
if flavor == "full":
    if "--x86-32" in sys.argv: os.makedirs(os.path.join(B, "lib", "x86"), exist_ok=True)  # emulator test only (no OCR there)
    for abi in ("arm64-v8a", "armeabi-v7a", "x86_64", "x86"):
        if os.path.isdir(os.path.join(B, "lib", abi)):
            shutil.copyfile(os.path.join(W, "wake", "jni", abi, "libtensorflowlite_jni.so"), os.path.join(B, "lib", abi, "libtensorflowlite_jni.so"))
    wd = os.path.join(B, "assets", "wakeword"); os.makedirs(wd, exist_ok=True)
    for src, dst in (("melspectrogram.tflite", "melspectrogram.tflite"), ("embedding_model.tflite", "embedding_model.tflite"), ("hey_jarvis_v0.1.tflite", "wakeword.tflite")):
        shutil.copyfile(os.path.join(W, "wake", src), os.path.join(wd, dst))
    open(os.path.join(wd, "phrase.txt"), "w").write("Hey Jarvis")
    open(os.path.join(wd, "LICENSE.txt"), "w").write("Wake word models: openWakeWord by David Scripka (github.com/dscripka/openWakeWord), CC BY-NC-SA 4.0. Runtime: LiteRT (Apache 2.0).\n")
    y = os.path.join(B, "apktool.yml"); t = open(y, encoding="utf-8").read()
    t = t.replace("doNotCompress:\n", "doNotCompress:\n- tflite\n- assets/wakeword/melspectrogram.tflite\n- assets/wakeword/embedding_model.tflite\n- assets/wakeword/wakeword.tflite\n", 1)
    open(y, "w", encoding="utf-8", newline="\n").write(t)
# 16 KB page-size: ML Kit OCR 17.0.0 native lib (64-bit) is 16 KB aligned; 32-bit phones never use 16 KB pages
if "--ocr16" in sys.argv:
    for abi in ("arm64-v8a", "x86_64"):
        src = os.path.join(W, "ocr17", abi, "libmlkit_google_ocr_pipeline.so")
        dst = os.path.join(B, "lib", abi, "libmlkit_google_ocr_pipeline.so")
        if os.path.exists(src) and os.path.exists(dst): shutil.copyfile(src, dst); print("OCR 16KB lib ->", abi)
sm = lambda *a: os.path.join(B, "smali", *a)

if BASE:
    # 3) notification listener: payment apps only (original parsed every app's notifications)
    p = sm("com", "rattle", "app", "service", "PaymentNotificationListenerService.smali")
    s = rd(p)
    i = s.index(".method public onNotificationPosted(Landroid/service/notification/StatusBarNotification;)V")
    j = s.index(":cond_1", i) + len(":cond_1")
    s = s[:j] + """
        invoke-static {v0}, Lcom/rattle/ext/Gate;->allowPackage(Ljava/lang/String;)Z
        move-result v1
        if-nez v1, :rattle_pkg_ok
        return-void
        :rattle_pkg_ok
    """ + s[j:]
    wr(p, s)

    # 4) privacy: the app's logger printed SMS/HTTP details to logcat -> silence it
    p = sm("Y2", "a.smali")
    for sig in [".method public static a(Ljava/lang/String;Ljava/lang/String;Ljava/lang/Throwable;)V",
                ".method public static c(Ljava/lang/String;Ljava/lang/String;)V"]:
        s = rd(p); i = s.index(sig); j = s.index("\n", s.index(".locals", i))
        wr(p, s[:j] + "\n    return-void" + s[j:])

    # 6) v2.6.0 bug: migration 4->5 never created the unique budgets index Room expects -> every
    #    v2.1 user crashed on first launch of 2.6. Dedupe then create it (verified by check_migration.py).
    p = sm("com", "rattle", "app", "data", "local", "DatabaseMigrations$MIGRATION_4_5$1.smali")
    s = rd(p)
    i = s.index(".method public migrate(LC1/a;)V"); j = s.index("return-void", i)
    fix = ""
    for sql in [l for l in rd(os.path.join(W, "migration_fix.sql")).splitlines() if l.strip()]:
        assert '"' not in sql and "\\" not in sql
        fix += '    const-string v0, "%s"\n    invoke-interface {p1, v0}, LC1/a;->l(Ljava/lang/String;)V\n\n' % sql
    wr(p, s[:j] + "# RATTLE-PATCH: missing budgets index\n" + fix + "    " + s[j:])

    p = os.path.join(B, "apktool.yml")
    s = rd(p)
    s = re.sub(r"versionCode: \d+", "versionCode: %d" % VERSION_CODE, s)
    s = re.sub(r"versionName: [\d.]+", "versionName: " + VERSION_NAME, s)
    wr(p, s)
else:
    # ---------------- smali hooks ----------------
    # 1) Application.onCreate -> Ext.init
    s = rd(sm("com", "rattle", "app", "RattleApplication.smali"))
    i = s.index(".method public final onCreate()V"); j = s.index("return-void", i)
    s = s[:j] + "invoke-static {p0}, Lcom/rattle/ext/Ext;->init(Landroid/app/Application;)V\n\n    " + s[j:]
    wr(sm("com", "rattle", "app", "RattleApplication.smali"), s)

    # 2) old ShakeService start/stop -> new GestureService (keeps old settings toggle working)
    p = sm("com", "rattle", "app", "service", "ShakeService$Companion.smali")
    replace_method_body(p, ".method public final start(Landroid/content/Context;)V",
                        "    .locals 1\n    const/4 v0, 0x1\n    invoke-static {p1, v0}, Lcom/rattle/ext/Gate;->shake(Landroid/content/Context;Z)V\n    return-void")
    replace_method_body(p, ".method public final stop(Landroid/content/Context;)V",
                        "    .locals 1\n    const/4 v0, 0x0\n    invoke-static {p1, v0}, Lcom/rattle/ext/Gate;->shake(Landroid/content/Context;Z)V\n    return-void")

    # 3) notification listener: payment apps only (original parsed every app's notifications)
    p = sm("com", "rattle", "app", "service", "PaymentNotificationListenerService.smali")
    s = rd(p)
    i = s.index(".method public onNotificationPosted(Landroid/service/notification/StatusBarNotification;)V")
    j = s.index(":cond_1", i) + len(":cond_1")
    s = s[:j] + """
        invoke-static {v0}, Lcom/rattle/ext/Gate;->allowPackage(Ljava/lang/String;)Z
        move-result v1
        if-nez v1, :rattle_pkg_ok
        return-void
        :rattle_pkg_ok
    """ + s[j:]
    wr(p, s)

    # 3b) Sheets: send the entry ID with every new row, so edits/deletes from Rattle+ update that row
    p = sm("com", "rattle", "app", "sync", "GoogleSheetsSyncManager.smali")
    s = rd(p)
    k = '    const-string p3, "currency"\n'
    assert s.count(k) == 1
    s = s.replace(k, '    invoke-static {v4, p2}, Lcom/rattle/ext/SheetsSync;->addId(Lorg/json/JSONObject;Ljava/lang/Object;)V\n\n' + k)
    wr(p, s)

    # 3c) old CSV export: formula-injection safe cells (note "=..." no longer runs in Excel)
    replace_method_body(sm("com", "rattle", "app", "util", "ExportImportHelper.smali"),
                        ".method public final generateCsv(Ljava/util/List;Ljava/lang/String;)Ljava/lang/String;",
                        "    .locals 1\n    invoke-static {p1, p2}, Lcom/rattle/ext/LegacyCsv;->generate(Ljava/util/List;Ljava/lang/String;)Ljava/lang/String;\n    move-result-object v0\n    return-object v0")

    # 3d) the app's own Quick Add screen -> new Quick Entry popup (tile, widget, notification, shortcuts)
    p = sm("com", "rattle", "app", "QuickAddActivity.smali")
    s = rd(p)
    k = "    invoke-super {p0, p1}, Landroidx/activity/ComponentActivity;->onCreate(Landroid/os/Bundle;)V\n"
    assert s.count(k) == 1
    s = s.replace(k, k + "\n    invoke-static {p0}, Lcom/rattle/ext/QuickEntryActivity;->redirect(Landroid/app/Activity;)Z\n    move-result v0\n    if-eqz v0, :rattle_qe_keep\n    return-void\n    :rattle_qe_keep\n")
    wr(p, s)

    # 4) privacy: the app's logger printed SMS/HTTP details to logcat -> silence it
    p = sm("Y2", "a.smali")
    for sig in [".method public static a(Ljava/lang/String;Ljava/lang/String;Ljava/lang/Throwable;)V",
                ".method public static c(Ljava/lang/String;Ljava/lang/String;)V"]:
        s = rd(p); i = s.index(sig); j = s.index("\n", s.index(".locals", i))
        wr(p, s[:j] + "\n    return-void" + s[j:])

    # 5) updater: verify SHA-256 before install; point to the v2.7 branch (play: no updates)
    p = os.path.join(B, "smali", "q3.1", "h.smali")
    method_insert_after(p, ".method public static c(Landroid/content/Context;Ljava/io/File;)Ljava/lang/Object;", ".locals 4",
                        "    invoke-static {p0, p1}, Lcom/rattle/ext/UpdateCheck;->verify(Landroid/content/Context;Ljava/io/File;)V")
    p = os.path.join(B, "smali", "q3.1", "c.smali")
    url = "https://raw.githubusercontent.com/yeshwanthkumardomala/RattleApp/v2.7/version.json" if flavor == "full" else "https://updates.invalid/none.json"
    sub_once(p, "https://raw.githubusercontent.com/yeshwanthkumardomala/RattleApp/main/version.json", url)

    # 6) v2.6.0 bug: migration 4->5 never created the unique budgets index Room expects -> every
    #    v2.1 user crashed on first launch of 2.6. Dedupe then create it (verified by check_migration.py).
    p = sm("com", "rattle", "app", "data", "local", "DatabaseMigrations$MIGRATION_4_5$1.smali")
    s = rd(p)
    i = s.index(".method public migrate(LC1/a;)V"); j = s.index("return-void", i)
    fix = ""
    for sql in [l for l in rd(os.path.join(W, "migration_fix.sql")).splitlines() if l.strip()]:
        assert '"' not in sql and "\\" not in sql
        fix += '    const-string v0, "%s"\n    invoke-interface {p1, v0}, LC1/a;->l(Ljava/lang/String;)V\n\n' % sql
    wr(p, s[:j] + "# RATTLE-PATCH: missing budgets index\n" + fix + "    " + s[j:])

    # ---------------- apktool.yml ----------------
    p = os.path.join(B, "apktool.yml")
    s = rd(p)
    s = re.sub(r"versionCode: \d+", "versionCode: %d" % VERSION_CODE, s)
    s = re.sub(r"versionName: [\d.]+", "versionName: " + VERSION_NAME, s)
    s = re.sub(r"targetSdkVersion: \d+", "targetSdkVersion: 36", s)
    wr(p, s)

    # ---------------- manifest ----------------
    p = os.path.join(B, "AndroidManifest.xml")
    m = rd(p)
    m = m.replace('android:compileSdkVersion="34" android:compileSdkVersionCodename="14"', 'android:compileSdkVersion="36" android:compileSdkVersionCodename="16"')
    m = m.replace('platformBuildVersionCode="34" platformBuildVersionName="14"', 'platformBuildVersionCode="36" platformBuildVersionName="16"')
    if flavor == "play":
        m = m.replace('<uses-permission android:name="android.permission.RECEIVE_SMS"/>', "")
        m = m.replace('<uses-permission android:name="android.permission.READ_SMS"/>', "")
        m = re.sub(r'<receiver android:exported="true" android:name="com.rattle.app.receiver.BankSmsReceiver".*?</receiver>', "", m, flags=re.S)
    else:
        m = m.replace('<uses-permission android:name="android.permission.INTERNET"/>',
                      '<uses-permission android:name="android.permission.INTERNET"/>\n    <uses-permission android:name="android.permission.REQUEST_INSTALL_PACKAGES"/>')
    # old ShakeService no longer used for capture; drop its microphone/dataSync types (Android 15 boot rules)
    m = m.replace('android:foregroundServiceType="dataSync|microphone|specialUse" android:name="com.rattle.app.service.ShakeService"',
                  'android:foregroundServiceType="specialUse" android:name="com.rattle.app.service.ShakeService"')
    m = m.replace('<uses-permission android:name="android.permission.FOREGROUND_SERVICE_DATA_SYNC"/>', "")
    m = m.replace('<uses-feature android:name="android.hardware.telephony" android:required="false"/>',
                  '<uses-feature android:name="android.hardware.telephony" android:required="false"/>\n    <uses-feature android:name="android.hardware.nfc" android:required="false"/>\n    <uses-feature android:name="android.hardware.sensor.proximity" android:required="false"/>\n    <uses-feature android:name="android.hardware.sensor.gyroscope" android:required="false"/>\n    <uses-feature android:name="android.hardware.microphone" android:required="false"/>')

    T = 'android:theme="@android:style/Theme.Material.NoActionBar"'
    acts = ["HistoryActivity", "ReportsActivity", "RemindersActivity", "SplitsActivity", "BackupActivity", "SyncActivity",
            "ShakeActivity", "SetupActivity", "SettingsActivity", "LegacyActivity"]
    comp = []
    # one app: Rattle+ has no launcher icon; it opens from the ⚡ button on the main screen (PlusButton), shortcuts and notifications
    comp.append('''        <activity android:exported="false" android:label="Rattle+" android:name="com.rattle.ext.HubActivity" %s/>''' % T)
    for a in acts:
        comp.append('        <activity android:exported="false" android:name="com.rattle.ext.%s" %s/>' % (a, T))
    comp.append('''        <activity android:exported="true" android:label="Add to Rattle" android:name="com.rattle.ext.CaptureActivity" %s android:excludeFromRecents="true">
                <intent-filter>
                    <action android:name="android.intent.action.SEND"/>
                    <category android:name="android.intent.category.DEFAULT"/>
                    <data android:mimeType="text/plain"/>
                </intent-filter>
                <intent-filter>
                    <action android:name="android.intent.action.SEND"/>
                    <category android:name="android.intent.category.DEFAULT"/>
                    <data android:mimeType="image/*"/>
                </intent-filter>
                <intent-filter>
                    <action android:name="com.rattle.ext.SCAN"/>
                    <category android:name="android.intent.category.DEFAULT"/>
                </intent-filter>
            </activity>''' % T)
    # new Quick Entry popup (see-through, smart category, More/Edit, today's total)
    comp.append('''        <activity android:exported="false" android:label="Quick Entry" android:name="com.rattle.ext.QuickEntryActivity" android:theme="@android:style/Theme.Translucent.NoTitleBar" android:excludeFromRecents="true" android:taskAffinity="com.rattle.quickentry" android:launchMode="singleTop" android:showWhenLocked="true" android:turnScreenOn="true" android:windowSoftInputMode="stateAlwaysVisible|adjustResize"/>''')
    comp.append('''        <activity android:exported="true" android:label="Rattle" android:name="com.rattle.ext.LinkActivity" android:theme="@android:style/Theme.Translucent.NoTitleBar" android:excludeFromRecents="true" android:noHistory="false">
                <intent-filter>
                    <action android:name="android.intent.action.VIEW"/>
                    <category android:name="android.intent.category.DEFAULT"/>
                    <category android:name="android.intent.category.BROWSABLE"/>
                    <data android:scheme="rattle"/>
                </intent-filter>
                <intent-filter>
                    <action android:name="android.nfc.action.NDEF_DISCOVERED"/>
                    <category android:name="android.intent.category.DEFAULT"/>
                    <data android:scheme="rattle"/>
                </intent-filter>
                <intent-filter>
                    <action android:name="android.intent.action.ASSIST"/>
                    <category android:name="android.intent.category.DEFAULT"/>
                </intent-filter>
            </activity>''')
    comp.append('''        <service android:exported="false" android:name="com.rattle.ext.GestureService" android:foregroundServiceType="specialUse|microphone">
                <property android:name="android.app.PROPERTY_SPECIAL_USE_FGS_SUBTYPE" android:value="Detects a deliberate double wrist-flick (and optional offline wake word) to open quick expense capture while the screen is on."/>
            </service>
            <receiver android:exported="true" android:name="com.rattle.ext.Tick">
                <intent-filter>
                    <action android:name="android.intent.action.BOOT_COMPLETED"/>
                    <action android:name="android.intent.action.MY_PACKAGE_REPLACED"/>
                </intent-filter>
            </receiver>
            <receiver android:exported="false" android:name="com.rattle.ext.PaidReceiver"/>
            <receiver android:exported="false" android:name="com.rattle.ext.ReplyReceiver"/>
            <receiver android:exported="true" android:label="Rattle: today &amp; month" android:name="com.rattle.ext.Widget">
                <intent-filter>
                    <action android:name="android.appwidget.action.APPWIDGET_UPDATE"/>
                </intent-filter>
                <meta-data android:name="android.appwidget.provider" android:resource="@xml/plus_widget_info"/>
            </receiver>''')
    m = m.replace("    </application>", "\n".join(comp) + "\n    </application>", 1)
    m = m.replace('<uses-permission android:name="android.permission.VIBRATE"/>',
                  '<uses-permission android:name="android.permission.VIBRATE"/>\n    <uses-permission android:name="android.permission.USE_BIOMETRIC"/>' if "USE_BIOMETRIC" not in m else '<uses-permission android:name="android.permission.VIBRATE"/>')
    wr(p, m)

    # ---------------- resources ----------------
    fp = os.path.join(B, "res", "xml", "file_paths.xml")
    sub_once(fp, "</paths>", '    <cache-path name="plus" path="plus/" />\n    <files-path name="receipts" path="receipts/" />\n    <files-path name="logs" path="logs/" />\n</paths>')
    shortcuts = os.path.join(B, "res", "xml", "shortcuts.xml")
    extra_sc = ""
    for sid, short, long_, host in [("plus_scan", "Scan receipt", "Scan a bill or screenshot", "scan"),
                                    ("plus_voice", "Voice add", "Say an expense", "voice"),
                                    ("plus_report", "Rattle+", "History, reports, reminders, backup", "hub")]:
        extra_sc += '''    <shortcut android:icon="@drawable/ic_quick_add_shortcut" android:enabled="true" android:shortcutId="%s" android:shortcutShortLabel="@string/%s" android:shortcutLongLabel="@string/%s_long">
            <intent android:targetPackage="com.rattle.app" android:action="android.intent.action.VIEW" android:targetClass="com.rattle.ext.LinkActivity" android:data="rattle://%s" />
        </shortcut>
    ''' % (sid, sid, sid, host)
    if NEW_PKG: extra_sc = extra_sc.replace('targetPackage="com.rattle.app"', 'targetPackage="%s"' % NEW_PKG)
    sub_once(shortcuts, "</shortcuts>", extra_sc + "</shortcuts>")
    st = os.path.join(B, "res", "values", "strings.xml")
    sub_once(st, "</resources>", '''    <string name="plus_scan">Scan receipt</string>
        <string name="plus_scan_long">Scan a bill or payment screenshot</string>
        <string name="plus_voice">Voice add</string>
        <string name="plus_voice_long">Say an expense</string>
        <string name="plus_report">Rattle+</string>
        <string name="plus_report_long">History, reports, reminders, backup</string>
    </resources>''')
    for root_, _, files in os.walk(EXTRA):
        for f in files:
            rel = os.path.relpath(os.path.join(root_, f), EXTRA)
            dst = os.path.join(B, rel)
            os.makedirs(os.path.dirname(dst), exist_ok=True)
            shutil.copy(os.path.join(root_, f), dst)
    wr(os.path.join(B, "assets", "flavor.txt"), flavor)
    if flavor == "play" or not keep_x86:
        pass  # libs filtered after build
# ---------------- build ----------------
# size trim: store native libs compressed (extractNativeLibs=true) -> APK download ~10 MB smaller
SMALL_LIBS = flavor == "full"
if SMALL_LIBS:
    m = os.path.join(B, "AndroidManifest.xml"); t = open(m, encoding="utf-8").read()
    assert t.count('android:extractNativeLibs="false"') == 1
    open(m, "w", encoding="utf-8", newline="\n").write(t.replace('android:extractNativeLibs="false"', 'android:extractNativeLibs="true"'))
unsigned = os.path.join(W, "Rattle_%s_unsigned.apk" % flavor)
r = subprocess.run([JAVA, "-jar", APKTOOL, "b", "-f", B, "-o", unsigned], capture_output=True, text=True)
if r.returncode != 0:
    print(r.stdout[-3000:], r.stderr[-3000:]); sys.exit(1)

# add Rattle+ dex (+ optional extra library dexes) and drop x86 libs for release builds
final_unsigned = unsigned.replace("_unsigned", "_merged")
zin = zipfile.ZipFile(unsigned)
names = zin.namelist()
n = 2
while "classes%d.dex" % n in names:
    n += 1
extra_dex = [DEX] if BASE else [DEX] + sorted(os.path.join(W, "ext", "libdex", f) for f in os.listdir(os.path.join(W, "ext", "libdex"))) if os.path.isdir(os.path.join(W, "ext", "libdex")) else [DEX]
with zipfile.ZipFile(final_unsigned, "w") as zout:
    for it in zin.infolist():
        if not keep_x86 and it.filename.startswith(("lib/x86_64/", "lib/x86/")):
            continue
        data = zin.read(it.filename)
        if SMALL_LIBS and it.filename.startswith("lib/") and it.filename.endswith(".so"):
            it.compress_type = zipfile.ZIP_DEFLATED   # ~45% smaller download; Android unpacks them at install
        zout.writestr(it, data)
    for d in extra_dex:
        zi = zipfile.ZipInfo("classes%d.dex" % n, date_time=(2026, 12, 8, 0, 0, 0))
        zi.compress_type = zipfile.ZIP_DEFLATED
        zout.writestr(zi, open(d, "rb").read())
        n += 1
zin.close()
outdir = os.path.join(R, "output")
os.makedirs(outdir, exist_ok=True)
# ---- update-safety: always the SAME key, so every new APK installs over the previous one ----
KS = os.path.join(R, "keys", "rattle-dyk.keystore")
PINNED_CERT = "1e08a903aef9c3a721510b64ec764d01d3d094eb954161b62544ea8f187b5953"
assert os.path.exists(KS), "missing keys/rattle-dyk.keystore - never sign with another key (updates would fail to install)"
if NEW_PKG:
    try:
        rel = json.load(open(os.path.join(R, "repo_v27", "version.json")))["versionCode"]
        assert VERSION_CODE >= rel, "versionCode %d is lower than released %d - bump it or phones refuse the update" % (VERSION_CODE, rel)
        if VERSION_CODE == rel: print("WARNING: versionCode %d equals the released build; bump it before publishing" % rel)
    except FileNotFoundError:
        pass
for f in os.listdir(os.path.join(W, "signed_" + flavor)) if os.path.isdir(os.path.join(W, "signed_" + flavor)) else []:
    os.remove(os.path.join(W, "signed_" + flavor, f))
r = subprocess.run([JAVA, "-jar", SIGNER, "-a", final_unsigned, "-o", os.path.join(W, "signed_" + flavor), "--allowResign",
                    "--ks", KS, "--ksAlias", "androiddebugkey", "--ksPass", "android", "--ksKeyPass", "android"], capture_output=True, text=True)
print(r.stdout[-800:])
assert PINNED_CERT in r.stdout.replace(":", "").lower(), "signing certificate changed - refusing (updates would not install over the old version)"
signed = [f for f in os.listdir(os.path.join(W, "signed_" + flavor)) if f.endswith(".apk")][0]
dst = os.path.join(outdir, "Rattle_v%s_%s%s.apk" % (VERSION_NAME, flavor, "_x86test" if keep_x86 else ""))
shutil.copy(os.path.join(W, "signed_" + flavor, signed), dst)
print("OK ->", dst, os.path.getsize(dst) // 1024, "KB")
