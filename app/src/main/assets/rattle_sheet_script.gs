/**
 * RATTLE 3 — Google Sheet sync + PC app.  (c) 2026 Yeshwanth Kumar Domala (DYK)
 *
 * Setup (once, about 5 minutes):
 *  1. Open a new Google Sheet (sheets.new) -> Extensions -> Apps Script.
 *  2. Delete everything there, paste this whole file, click Save.
 *  3. Deploy -> New deployment -> type "Web app". Execute as: Me. Who has access: Anyone. Deploy, allow access.
 *  4. Copy the Web app URL (ends with /exec) into Rattle on your phone: Settings -> Google Sheets.
 *  5. On your PC, open the same URL in a browser and enter your Rattle ID. That's the PC app.
 *
 * Updating later: paste the new code, then Deploy -> Manage deployments -> Edit -> Version: New version -> Deploy.
 * Google Drive backups (optional): after updating, choose the function "authorizeDrive" at the top and click Run once,
 * then allow access. Rattle then saves its encrypted nightly backup in the Drive folder "Rattle Backups" (last 14 kept).
 * Your Rattle ID below is the only key to your data. Keep the URL and the ID private.
 */
var RATTLE_ID = "__RATTLE_ID__";

var SHEET = "Rattle Expenses";
var GONE = "Rattle Deleted";
var GOALS = "Rattle Goals";
var GHEAD = ["Goal", "Target", "Saved", "Deadline", "ID", "Updated"];
var HEAD = ["Date", "Time", "Amount", "Category", "Wallet", "Note", "Type", "Trip", "ID", "Updated", "Device", "Timestamp"];

function ok_(key) { return RATTLE_ID && String(key || "").trim().toUpperCase() === RATTLE_ID.toUpperCase(); }
function json_(o) { return ContentService.createTextOutput(JSON.stringify(o)).setMimeType(ContentService.MimeType.JSON); }
function safe_(v) { if (v === null || v === undefined) return ""; var s = String(v); return /^[=+\-@\t\r]/.test(s) ? "'" + s : s; }
function unsafe_(v) { var s = String(v === null || v === undefined ? "" : v); return s.charAt(0) === "'" ? s.substring(1) : s; }

function sheet_() {
  var ss = SpreadsheetApp.getActiveSpreadsheet();
  var sh = ss.getSheetByName(SHEET);
  if (!sh) {
    sh = ss.insertSheet(SHEET, 0);
    sh.getRange(1, 1, 1, HEAD.length).setValues([HEAD]).setFontWeight("bold").setBackground("#10483B").setFontColor("#FFFFFF");
    sh.setFrozenRows(1);
    sh.setColumnWidths(1, HEAD.length, 110); sh.setColumnWidth(6, 260); sh.setColumnWidth(9, 280);
    sh.hideColumns(10, 3); // Updated / Device / Timestamp are for syncing
    sh.getRange("C:C").setNumberFormat("#,##0.00");
  }
  // upgrade an older Rattle sheet: add the newer columns if missing
  var have = sh.getRange(1, 1, 1, Math.max(sh.getLastColumn(), 1)).getValues()[0];
  if (have.length < HEAD.length || have[6] !== "Type") sh.getRange(1, 1, 1, HEAD.length).setValues([HEAD]);
  return sh;
}
function gone_() {
  var ss = SpreadsheetApp.getActiveSpreadsheet();
  var sh = ss.getSheetByName(GONE);
  if (!sh) { sh = ss.insertSheet(GONE); sh.getRange(1, 1, 1, 2).setValues([["ID", "Deleted"]]); sh.hideSheet(); }
  return sh;
}

function goalsSheet_() {
  var ss = SpreadsheetApp.getActiveSpreadsheet();
  var sh = ss.getSheetByName(GOALS);
  if (!sh) { sh = ss.insertSheet(GOALS); sh.getRange(1, 1, 1, GHEAD.length).setValues([GHEAD]).setFontWeight("bold").setBackground("#10483B").setFontColor("#FFFFFF"); sh.setFrozenRows(1); }
  return sh;
}
function goalRow_(sh, id) {
  var last = sh.getLastRow(); if (last < 2) return -1;
  var ids = sh.getRange(2, 5, last - 1, 1).getValues();
  for (var i = 0; i < ids.length; i++) if (String(ids[i][0]) === String(id)) return i + 2;
  return -1;
}
function goalPut_(g) {
  var sh = goalsSheet_(); if (!g.id) g.id = Utilities.getUuid(); g.updated = Number(g.updated) || Date.now();
  var row = goalRow_(sh, g.id);
  var vals = [safe_(g.name), Number(g.target) || 0, Number(g.saved) || 0, String(g.deadline || ""), String(g.id), g.updated];
  if (row > 0) { if (Number(sh.getRange(row, 6).getValue()) > g.updated) return; sh.getRange(row, 1, 1, GHEAD.length).setValues([vals]); }
  else sh.appendRow(vals);
}
function goalDel_(id) { var sh = goalsSheet_(); var r = goalRow_(sh, id); if (r > 0) sh.deleteRow(r); gone_().appendRow(["goal:" + id, Date.now()]); }
function goals_(since) {
  var sh = goalsSheet_(); var last = sh.getLastRow();
  var rows = last < 2 ? [] : sh.getRange(2, 1, last - 1, GHEAD.length).getValues();
  var tz = Session.getScriptTimeZone();
  return rows.map(function (r) {
    return { id: String(r[4]), name: unsafe_(r[0]), target: Number(r[1]) || 0, saved: Number(r[2]) || 0,
             deadline: r[3] instanceof Date ? Utilities.formatDate(r[3], tz, "yyyy-MM-dd") : String(r[3] || ""), updated: Number(r[5]) || 0 };
  }).filter(function (g) { return g.id && g.updated >= (Number(since) || 0); });
}

function rowOf_(sh, id) {
  var last = sh.getLastRow(); if (last < 2) return -1;
  var ids = sh.getRange(2, 9, last - 1, 1).getValues();
  var want = String(id);
  for (var i = ids.length - 1; i >= 0; i--) if (unsafe_(ids[i][0]) === want) return i + 2;
  return -1;
}

function toRow_(e) {
  var d = new Date(Number(e.ts) || Date.now());
  var tz = Session.getScriptTimeZone();
  return [Utilities.formatDate(d, tz, "yyyy-MM-dd"), Utilities.formatDate(d, tz, "HH:mm"), Number(e.amount) || 0,
          safe_(e.category || "Other"), safe_(e.wallet || "Cash"), safe_(e.note || ""), safe_(e.kind || "EXPENSE"),
          safe_(e.trip || ""), String(e.id), Number(e.updated) || Date.now(), safe_(e.device || ""), Number(e.ts) || Date.now()];
}

function fromRow_(r) {
  var tz = Session.getScriptTimeZone();
  var date = r[0] instanceof Date ? Utilities.formatDate(r[0], tz, "yyyy-MM-dd") : String(r[0]);
  var time = r[1] instanceof Date ? Utilities.formatDate(r[1], tz, "HH:mm") : String(r[1] || "12:00");
  // exact time when Rattle wrote the row; date + time text only for rows typed into the sheet by hand
  var ts = Number(r[11]) || new Date(date + "T" + (time.length === 5 ? time + ":00" : time)).getTime();
  return { id: unsafe_(r[8]), ts: isNaN(ts) ? 0 : ts, amount: Number(r[2]) || 0, category: unsafe_(r[3]), wallet: unsafe_(r[4]),
           note: unsafe_(r[5]), kind: unsafe_(r[6]) || "EXPENSE", trip: unsafe_(r[7]), updated: Number(r[9]) || 0, device: unsafe_(r[10]) };
}

function upsert_(e) {
  var sh = sheet_();
  if (!e.id) e.id = Utilities.getUuid();
  e.updated = Number(e.updated) || Date.now();
  var row = rowOf_(sh, e.id);
  if (row > 0) {
    var cur = fromRow_(sh.getRange(row, 1, 1, HEAD.length).getValues()[0]);
    if (cur.updated > e.updated) return cur; // a newer edit is already there
    sh.getRange(row, 1, 1, HEAD.length).setValues([toRow_(e)]);
  } else sh.appendRow(toRow_(e));
  return e;
}

function remove_(id) {
  var sh = sheet_(); var row = rowOf_(sh, id);
  if (row > 0) sh.deleteRow(row);
  gone_().appendRow([String(id), Date.now()]);
}

function list_(since) {
  since = Number(since) || 0;
  var sh = sheet_(); var last = sh.getLastRow();
  var rows = last < 2 ? [] : sh.getRange(2, 1, last - 1, HEAD.length).getValues();
  var items = [];
  for (var i = 0; i < rows.length; i++) { var e = fromRow_(rows[i]); if (e.id && e.updated >= since) items.push(e); }
  var g = gone_(); var gl = g.getLastRow();
  var all = gl < 2 ? [] : g.getRange(2, 1, gl - 1, 2).getValues().filter(function (r) { return Number(r[1]) >= since; }).map(function (r) { return String(r[0]); });
  var dels = all.filter(function (x) { return x.indexOf("goal:") !== 0; });
  var gdels = all.filter(function (x) { return x.indexOf("goal:") === 0; }).map(function (x) { return x.substring(5); });
  return { status: "success", now: Date.now(), items: items, deleted: dels, goals: goals_(since), goalsDeleted: gdels };
}

// ---------------- phone API (JSON) ----------------
function doPost(e) {
  var lock = LockService.getScriptLock();
  if (!lock.tryLock(30000)) return json_({ status: "error", message: "Busy, retry" });
  try {
    var d = JSON.parse(e.postData.contents || "{}");
    if (!ok_(d.key || (e.parameter && e.parameter.key))) return json_({ status: "error", message: "Unauthorized" });
    if (d.action === "delete") { remove_(d.id); return json_({ status: "success" }); }
    if (d.action === "upsert") { upsert_(d); return json_({ status: "success" }); }
    if (d.action === "list") return json_(list_(d.since));
    if (d.action === "goal_put") { goalPut_(d); return json_({ status: "success" }); }
    if (d.action === "goal_delete") { goalDel_(d.id); return json_({ status: "success" }); }
    if (d.action === "backup_put") return json_(backupPut_(d.name, d.data));
    return json_({ status: "error", message: "Unknown action" });
  } catch (err) { return json_({ status: "error", message: String(err) }); }
  finally { lock.releaseLock(); }
}

// ---------------- Google Drive backups (encrypted on the phone; the script never sees the password) ----------------
var BACKUP_FOLDER = "Rattle Backups";
var BACKUP_KEEP = 14;
function backupFolder_() {
  var it = DriveApp.getFoldersByName(BACKUP_FOLDER);
  return it.hasNext() ? it.next() : DriveApp.createFolder(BACKUP_FOLDER);
}
function backupPut_(name, data) {
  name = String(name || "");
  if (!/^Rattle_[A-Za-z0-9_\-]+\.rattle$/.test(name) || !data) return { status: "error", message: "Bad backup" };
  var folder = backupFolder_();
  var same = folder.getFilesByName(name);
  while (same.hasNext()) same.next().setTrashed(true);
  folder.createFile(Utilities.newBlob(Utilities.base64Decode(data), "application/octet-stream", name));
  var all = [], it = folder.getFiles();
  while (it.hasNext()) { var f = it.next(); if (/^Rattle_auto_/.test(f.getName())) all.push(f); }
  all.sort(function (a, b) { return a.getName() < b.getName() ? 1 : -1; });
  for (var i = BACKUP_KEEP; i < all.length; i++) all[i].setTrashed(true);
  return { status: "success", folder: folder.getUrl(), kept: Math.min(all.length, BACKUP_KEEP) };
}
/** Run this once from the Apps Script editor to allow Drive access for backups. */
function authorizeDrive() { Logger.log("Rattle backups folder: " + backupFolder_().getUrl()); }

function doGet(e) {
  var p = (e && e.parameter) || {};
  if (p.action === "ping") return json_({ status: ok_(p.key) ? "success" : "error", message: ok_(p.key) ? "Rattle sheet connected" : "Unauthorized", app: "Rattle" });
  if (p.action === "list") { if (!ok_(p.key)) return json_({ status: "error", message: "Unauthorized" }); return json_(list_(p.since)); }
  return HtmlService.createHtmlOutput(PC_APP).setTitle("Rattle").addMetaTag("viewport", "width=device-width, initial-scale=1")
    .setXFrameOptionsMode(HtmlService.XFrameOptionsMode.DEFAULT);
}

// ---------------- PC app API (called from the page with google.script.run) ----------------
function pcList(key) { if (!ok_(key)) throw new Error("Wrong Rattle ID"); return list_(0); }
function pcSave(key, e) { if (!ok_(key)) throw new Error("Wrong Rattle ID"); e.device = "PC"; e.updated = Date.now(); return upsert_(e); }
function pcGoalAdd(key, id, amount) {
  if (!ok_(key)) throw new Error("Wrong Rattle ID");
  var g = goals_(0).filter(function (x) { return x.id === id; })[0]; if (!g) throw new Error("Goal not found");
  g.saved = Math.round((Number(g.saved) + Number(amount)) * 100) / 100; g.updated = Date.now(); goalPut_(g); return g;
}
function pcDelete(key, id) { if (!ok_(key)) throw new Error("Wrong Rattle ID"); remove_(id); return true; }

var PC_APP = '<!doctype html><html><head><meta charset="utf-8"><title>Rattle</title>' +
'<link href="https://fonts.googleapis.com/css2?family=IBM+Plex+Sans:wght@400;500;600&display=swap" rel="stylesheet">' +
'<style>' +
':root{--bg:#F5F3EE;--card:#fff;--ink:#191C1B;--sub:#5B605C;--line:#E2DED5;--pine:#10483B;--soft:#D5EADF;--red:#B3261E;--green:#237A57}' +
'@media (prefers-color-scheme:dark){:root{--bg:#0F1211;--card:#181C1A;--ink:#E3E6E3;--sub:#A9B0AC;--line:#2E3532;--pine:#7FD6B0;--soft:#13503F;--red:#F2B8B5;--green:#7FD6B0}}' +
'*{box-sizing:border-box}body{margin:0;background:var(--bg);color:var(--ink);font:15px/1.45 "IBM Plex Sans",system-ui,sans-serif;font-feature-settings:"tnum"}' +
'header{display:flex;align-items:center;gap:16px;padding:18px 28px;border-bottom:1px solid var(--line);background:var(--card);position:sticky;top:0;z-index:2}' +
'header h1{font-size:19px;margin:0;font-weight:600;flex:1}main{max-width:1080px;margin:0 auto;padding:24px 28px 80px}' +
'button,select,input{font:inherit;color:inherit}button{cursor:pointer;border-radius:12px;border:1px solid var(--line);background:var(--card);padding:9px 16px;min-height:44px}' +
'button.primary{background:var(--pine);color:var(--bg);border-color:var(--pine);font-weight:600}button:focus-visible,input:focus-visible,select:focus-visible{outline:2px solid var(--pine);outline-offset:2px}' +
'input,select{border:1px solid var(--line);background:var(--card);border-radius:12px;padding:10px 12px;min-height:44px;width:100%}' +
'.row{display:flex;gap:12px;align-items:center;flex-wrap:wrap}.grid{display:grid;grid-template-columns:repeat(auto-fit,minmax(200px,1fr));gap:12px}' +
'.card{background:var(--card);border:1px solid var(--line);border-radius:20px;padding:18px}.label{color:var(--sub);font-size:13px}.big{font-size:30px;font-weight:600}' +
'table{width:100%;border-collapse:collapse}td,th{padding:10px 8px;border-bottom:1px solid var(--line);text-align:left}th{color:var(--sub);font-size:12px;font-weight:600;text-transform:uppercase;letter-spacing:.04em}' +
'td.r,th.r{text-align:right}tr.click{cursor:pointer}tr.click:hover{background:var(--bg)}.inc{color:var(--green)}.muted{color:var(--sub)}' +
'.bar{height:6px;border-radius:6px;background:var(--line);overflow:hidden}.bar i{display:block;height:100%;background:var(--pine)}' +
'dialog{border:none;border-radius:24px;padding:24px;background:var(--card);color:var(--ink);width:min(440px,92vw)}dialog::backdrop{background:rgba(0,0,0,.4)}' +
'.err{color:var(--red);font-size:13px;min-height:18px}#login{max-width:420px;margin:12vh auto}.toast{position:fixed;bottom:20px;left:50%;transform:translateX(-50%);background:var(--ink);color:var(--bg);padding:12px 18px;border-radius:12px;display:none}' +
'.split{display:grid;grid-template-columns:2fr 1fr;gap:12px;align-items:start}td:first-child,td.r{white-space:nowrap}.grid>*,.split>*,.row>*{min-width:0}table{table-layout:auto}main,header{max-width:100vw}' +
'@media (max-width:760px){.split{grid-template-columns:1fr}}' +
'@media (max-width:640px){main{padding:16px}header{padding:12px 14px;flex-wrap:wrap;gap:8px}header h1{flex-basis:100%}header .primary{margin-left:auto}.hide-s{display:none}.grid{grid-template-columns:1fr 1fr}.big{font-size:22px}body{overflow-x:hidden}#q{flex-basis:100%}}' +
'</style></head><body>' +
'<div id="login" class="card"><h2 style="margin-top:0">Rattle on your PC</h2><p class="muted">Enter the Rattle ID shown on your phone (Settings › Google Sheets).</p>' +
'<input id="key" placeholder="RTL-XXXX-XXXX" autocomplete="off" aria-label="Rattle ID"><div class="err" id="lerr"></div>' +
'<button class="primary" style="width:100%;margin-top:8px" onclick="login()">Open my ledger</button></div>' +
'<div id="app" hidden><header><h1>Rattle</h1><button onclick="move(-1)" aria-label="Previous month">‹</button><b id="month"></b><button onclick="move(1)" aria-label="Next month">›</button>' +
'<button class="primary" onclick="edit()">+ Add expense</button></header><main>' +
'<div class="grid"><div class="card"><div class="label">Spent</div><div class="big" id="spent"></div></div><div class="card"><div class="label">Income</div><div class="big inc" id="income"></div></div>' +
'<div class="card"><div class="label">Entries</div><div class="big" id="count"></div></div></div>' +
'<div class="row" style="margin:20px 0 8px"><input id="q" placeholder="Search notes, categories, amounts" oninput="render()" style="flex:1"><button onclick="csv()">Download CSV</button><button onclick="load()">Refresh</button></div>' +
'<div class="split"><div class="card" style="padding:6px 12px"><table><thead><tr><th>Date</th><th>Note</th><th class="hide-s">Category</th><th class="hide-s">Wallet</th><th class="r">Amount</th></tr></thead><tbody id="rows"></tbody></table><p id="empty" class="muted" hidden style="padding:16px">No entries this month.</p></div>' +
'<div><div class="card"><b>By category</b> <span class="muted" style="font-size:13px">vs last month</span><div id="cats" style="margin-top:12px"></div></div>' +
'<div class="card" style="margin-top:12px"><b>Last 6 months</b><div id="trend" style="margin-top:12px"></div></div>' +
'<div class="card" style="margin-top:12px"><b>Savings goals</b><div id="goals" style="margin-top:12px"></div></div></div></div></main></div>' +
'<dialog id="dlg"><h3 id="dtitle" style="margin-top:0">Add expense</h3><div class="grid" style="grid-template-columns:1fr 1fr">' +
'<label>Amount<input id="f_amount" inputmode="decimal"></label><label>Type<select id="f_kind"><option value="EXPENSE">Expense</option><option value="INCOME">Income</option></select></label>' +
'<label>Category<input id="f_category" list="catlist"></label><label>Wallet<input id="f_wallet" list="walist"></label>' +
'<label>Date<input id="f_date" type="date"></label><label>Time<input id="f_time" type="time"></label></div>' +
'<label>Note<input id="f_note"></label><label>Trip<input id="f_trip"></label><div class="err" id="derr"></div>' +
'<div class="row" style="justify-content:flex-end;margin-top:12px"><button id="delbtn" onclick="del()" style="color:var(--red);margin-right:auto">Delete</button><button onclick="dlg.close()">Cancel</button><button class="primary" onclick="save()">Save</button></div></dialog>' +
'<datalist id="catlist"></datalist><datalist id="walist"></datalist><div class="toast" id="toast"></div>' +
'<script>' +
'var KEY=localStorage.getItem("rattle_id")||"",ALL=[],GOALS=[],VIEW=new Date(),CUR=null;' +
'function $(i){return document.getElementById(i)}function money(n){return "\\u20B9"+Number(n).toLocaleString("en-IN",{maximumFractionDigits:2})}' +
'function toast(t){var e=$("toast");e.textContent=t;e.style.display="block";setTimeout(function(){e.style.display="none"},2500)}' +
'function login(){KEY=$("key").value.trim();$("lerr").textContent="Checking\\u2026";load(true)}' +
'function load(first){google.script.run.withSuccessHandler(function(r){localStorage.setItem("rattle_id",KEY);ALL=r.items;GOALS=r.goals||[];$("login").hidden=true;$("app").hidden=false;render()})' +
'.withFailureHandler(function(e){if(first||!ALL.length){$("login").hidden=false;$("app").hidden=true;$("lerr").textContent=e.message||"Couldn\\u2019t connect"}else toast(e.message)}).pcList(KEY)}' +
'function ym(d){return d.getFullYear()+"-"+String(d.getMonth()+1).padStart(2,"0")}function move(n){VIEW.setMonth(VIEW.getMonth()+n);render()}' +
'function render(){var m=ym(VIEW),q=$("q").value.toLowerCase();$("month").textContent=VIEW.toLocaleString("en-IN",{month:"long",year:"numeric"});' +
'var list=ALL.filter(function(e){var d=new Date(e.ts);return ym(d)===m&&(!q||(e.note+" "+e.category+" "+e.amount+" "+e.trip).toLowerCase().indexOf(q)>=0)}).sort(function(a,b){return b.ts-a.ts});' +
'var sp=0,inc=0,cats={};list.forEach(function(e){if(e.kind==="INCOME")inc+=e.amount;else if(e.kind!=="TRANSFER"){sp+=e.amount;cats[e.category]=(cats[e.category]||0)+e.amount}});' +
'$("spent").textContent=money(sp);$("income").textContent=money(inc);$("count").textContent=list.length;' +
'$("rows").innerHTML=list.map(function(e,i){var d=new Date(e.ts);return "<tr class=click onclick=edit(\\""+e.id+"\\")><td>"+d.toLocaleDateString("en-IN",{day:"numeric",month:"short"})+"</td><td>"+esc(e.note||e.category)+(e.trip?" <span class=muted>\\u00B7 "+esc(e.trip)+"</span>":"")+"</td><td class=hide-s>"+esc(e.category)+"</td><td class=hide-s>"+esc(e.wallet)+"</td><td class=\\"r"+(e.kind==="INCOME"?" inc":"")+"\\">"+(e.kind==="INCOME"?"+":"")+money(e.amount)+"</td></tr>"}).join("");' +
'$("empty").hidden=list.length>0;var ks=Object.keys(cats).sort(function(a,b){return cats[b]-cats[a]});' +
'var pv=new Date(VIEW);pv.setMonth(pv.getMonth()-1);var pm=ym(pv),prev={};ALL.forEach(function(e){if(ym(new Date(e.ts))===pm&&e.kind==="EXPENSE")prev[e.category]=(prev[e.category]||0)+e.amount});' +
'var mx=Math.max.apply(null,ks.map(function(k){return Math.max(cats[k],prev[k]||0)}).concat([1]));' +
'$("cats").innerHTML=ks.length?ks.map(function(k){var d=cats[k]-(prev[k]||0);return "<div style=margin-bottom:14px><div class=row style=justify-content:space-between><span>"+esc(k)+"</span><b>"+money(cats[k])+"</b></div><div class=bar><i style=width:"+Math.round(cats[k]*100/mx)+"%></i></div><div class=bar style=margin-top:3px;opacity:.45><i style=width:"+Math.round((prev[k]||0)*100/mx)+"%></i></div><div class=muted style=font-size:12px>"+(prev[k]?(d>=0?"+":"\u2212")+money(Math.abs(d))+" vs last month":"new this month")+"</div></div>"}).join(""):"<p class=muted>Nothing yet.</p>";' +
'var tr=[];for(var i=5;i>=0;i--){var t=new Date(VIEW);t.setDate(1);t.setMonth(t.getMonth()-i);var k2=ym(t),s2=0;ALL.forEach(function(e){if(e.kind==="EXPENSE"&&ym(new Date(e.ts))===k2)s2+=e.amount});tr.push([t,s2])}' +
'var tm=Math.max.apply(null,tr.map(function(x){return x[1]}).concat([1]));$("trend").innerHTML="<div style=display:flex;gap:8px;align-items:flex-end;height:120px>"+tr.map(function(x,i){return "<div style=flex:1;text-align:center><div title=\\""+money(x[1])+"\\" style=\\"height:"+Math.max(2,Math.round(x[1]*100/tm))+"px;background:var(--pine);border-radius:6px;opacity:"+(i===5?1:.55)+"\\"></div><div class=muted style=font-size:11px;margin-top:4px>"+x[0].toLocaleString("en-IN",{month:"short"})+"</div></div>"}).join("")+"</div>";' +
'$("goals").innerHTML=GOALS.length?GOALS.map(function(g){var p=g.target?Math.min(100,Math.round(g.saved*100/g.target)):0;return "<div style=margin-bottom:14px><div class=row style=justify-content:space-between><span>"+esc(g.name)+"</span><b>"+p+"%</b></div><div class=bar><i style=width:"+p+"%></i></div><div class=row style=justify-content:space-between;margin-top:4px><span class=muted style=font-size:12px>"+money(g.saved)+" of "+money(g.target)+(g.deadline?" \u00B7 by "+g.deadline:"")+"</span><button style=min-height:32px;padding:4px_10px onclick=addGoal(\\""+g.id+"\\")>Add money</button></div></div>"}).join("").replace(/padding:4px_10px/g,"padding:4px 10px"):"<p class=muted>Create goals in the Rattle app (Plan tab).</p>";' +
'var cs={},ws={};ALL.forEach(function(e){cs[e.category]=1;ws[e.wallet]=1});$("catlist").innerHTML=Object.keys(cs).map(function(c){return "<option value=\\""+esc(c)+"\\">"}).join("");$("walist").innerHTML=Object.keys(ws).map(function(c){return "<option value=\\""+esc(c)+"\\">"}).join("")}' +
'function addGoal(id){var a=parseFloat(prompt("Amount to add to this goal (\u20B9)")||"");if(!(a>0))return;google.script.run.withSuccessHandler(function(){toast("Added to goal");load()}).withFailureHandler(function(x){toast(x.message)}).pcGoalAdd(KEY,id,a)}' +
'function esc(s){return String(s||"").replace(/[&<>"]/g,function(c){return {"&":"&amp;","<":"&lt;",">":"&gt;","\\"":"&quot;"}[c]})}' +
'function edit(id){CUR=ALL.filter(function(e){return e.id===id})[0]||null;var e=CUR||{amount:"",kind:"EXPENSE",category:"Food",wallet:"Cash",note:"",trip:"",ts:Date.now()};var d=new Date(e.ts);' +
'$("dtitle").textContent=CUR?"Edit entry":"Add expense";$("f_amount").value=e.amount;$("f_kind").value=e.kind==="INCOME"?"INCOME":"EXPENSE";$("f_category").value=e.category;$("f_wallet").value=e.wallet;$("f_note").value=e.note;$("f_trip").value=e.trip||"";' +
'$("f_date").value=d.getFullYear()+"-"+String(d.getMonth()+1).padStart(2,"0")+"-"+String(d.getDate()).padStart(2,"0");$("f_time").value=String(d.getHours()).padStart(2,"0")+":"+String(d.getMinutes()).padStart(2,"0");' +
'$("delbtn").hidden=!CUR;$("derr").textContent="";dlg.showModal();$("f_amount").focus()}' +
'function save(){var a=parseFloat(String($("f_amount").value).replace(/,/g,""));if(!(a>0)){$("derr").textContent="Enter an amount above zero";return}' +
'var e={id:CUR?CUR.id:"",amount:a,kind:$("f_kind").value,category:$("f_category").value||"Other",wallet:$("f_wallet").value||"Cash",note:$("f_note").value,trip:$("f_trip").value,ts:new Date($("f_date").value+"T"+($("f_time").value||"12:00")+":00").getTime()};' +
'google.script.run.withSuccessHandler(function(s){dlg.close();toast("Saved \\u00B7 your phone gets it on its next sync");load()}).withFailureHandler(function(x){$("derr").textContent=x.message}).pcSave(KEY,e)}' +
'function del(){if(!CUR||!confirm("Delete this entry from Rattle on all devices?"))return;google.script.run.withSuccessHandler(function(){dlg.close();toast("Deleted");load()}).withFailureHandler(function(x){$("derr").textContent=x.message}).pcDelete(KEY,CUR.id)}' +
'function csv(){var rows=[["Date","Type","Amount","Category","Wallet","Note","Trip"]].concat(ALL.map(function(e){return [new Date(e.ts).toISOString().slice(0,16).replace("T"," "),e.kind,e.amount,e.category,e.wallet,e.note,e.trip]}));' +
'var s="\\uFEFF"+rows.map(function(r){return r.map(function(v){v=String(v==null?"":v);if(/^[=+\\-@]/.test(v))v="\\x27"+v;return "\\""+v.replace(/"/g,"\\"\\"")+"\\""}).join(",")}).join("\\r\\n");' +
'var a=document.createElement("a");a.href=URL.createObjectURL(new Blob([s],{type:"text/csv"}));a.download="Rattle.csv";a.click()}' +
'$("key").value=KEY;if(KEY)load(true);$("key").addEventListener("keydown",function(e){if(e.key==="Enter")login()});' +
'</script></body></html>';
