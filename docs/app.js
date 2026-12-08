// Rattle for PC — by Yeshwanth Kumar Domala (DYK). © 2026. All rights reserved.
// Private by design: data lives only in the user's Google Drive appDataFolder, end-to-end encrypted.
'use strict';
const SCOPE = 'https://www.googleapis.com/auth/drive.appdata';
const CATS = ['FOOD', 'TRANSPORT', 'SHOPPING', 'BILLS', 'HEALTH', 'FUN', 'OTHER'];
const CAT_LABEL = { FOOD: 'Food', TRANSPORT: 'Transport', SHOPPING: 'Shopping', BILLS: 'Bills', HEALTH: 'Health', FUN: 'Fun', OTHER: 'Other' };
const CAT_COLOR = { FOOD: '#E76F51', TRANSPORT: '#2A9D8F', SHOPPING: '#E9C46A', BILLS: '#F4A261', HEALTH: '#457B9D', FUN: '#9C6644', OTHER: '#6C757D' };
const ITER = 210000;
const $ = (id) => document.getElementById(id);
let token = null, password = null, myFileId = null;
let state = { wallets: [], budgets: [], expenses: new Map(), income: new Map(), reminders: new Map(), tombstones: new Map() };
let view = { y: new Date().getFullYear(), m: new Date().getMonth(), q: '', cat: '' };
let dirty = false;
const deviceId = localStorage.getItem('rattle_web_device') || (() => { const d = 'web-' + crypto.getRandomValues(new Uint32Array(1))[0].toString(16); localStorage.setItem('rattle_web_device', d); return d; })();
const myName = 'rattle-' + deviceId + '.bin';

// ---------- crypto (same format as the Android app: "RTL1" | salt16 | iv12 | AES-GCM(gzip(json))) ----------
async function deriveKey(pw, salt) {
  const base = await crypto.subtle.importKey('raw', new TextEncoder().encode(pw), 'PBKDF2', false, ['deriveKey']);
  return crypto.subtle.deriveKey({ name: 'PBKDF2', salt, iterations: ITER, hash: 'SHA-256' }, base, { name: 'AES-GCM', length: 256 }, false, ['encrypt', 'decrypt']);
}
async function gzip(bytes) { return new Uint8Array(await new Response(new Blob([bytes]).stream().pipeThrough(new CompressionStream('gzip'))).arrayBuffer()); }
async function gunzip(bytes) { return new Uint8Array(await new Response(new Blob([bytes]).stream().pipeThrough(new DecompressionStream('gzip'))).arrayBuffer()); }
async function decryptBlob(buf) {
  const b = new Uint8Array(buf);
  if (b.length < 32 || String.fromCharCode(...b.slice(0, 4)) !== 'RTL1') throw new Error('Not a Rattle file');
  const key = await deriveKey(password, b.slice(4, 20));
  let plain;
  try { plain = await crypto.subtle.decrypt({ name: 'AES-GCM', iv: b.slice(20, 32) }, key, b.slice(32)); }
  catch { throw new Error('Wrong sync password'); }
  return JSON.parse(new TextDecoder().decode(await gunzip(new Uint8Array(plain))));
}
async function encryptJson(obj) {
  const salt = crypto.getRandomValues(new Uint8Array(16)), iv = crypto.getRandomValues(new Uint8Array(12));
  const key = await deriveKey(password, salt);
  const ct = new Uint8Array(await crypto.subtle.encrypt({ name: 'AES-GCM', iv }, key, await gzip(new TextEncoder().encode(JSON.stringify(obj)))));
  const out = new Uint8Array(32 + ct.length);
  out.set([82, 84, 76, 49]); out.set(salt, 4); out.set(iv, 20); out.set(ct, 32);
  return out;
}

// ---------- Google sign-in + Drive appDataFolder ----------
function signIn(clientId) {
  return new Promise((res, rej) => {
    const tc = google.accounts.oauth2.initTokenClient({ client_id: clientId, scope: SCOPE, callback: (r) => r.error ? rej(new Error(r.error)) : res(r.access_token) });
    tc.requestAccessToken({ prompt: '' });
  });
}
async function drive(path, opt = {}) {
  const r = await fetch('https://www.googleapis.com' + path, { ...opt, headers: { Authorization: 'Bearer ' + token, ...(opt.headers || {}) } });
  if (!r.ok) throw new Error('Drive ' + r.status + ': ' + (await r.text()).slice(0, 200));
  return r;
}
async function pull() {
  const files = (await (await drive('/drive/v3/files?spaces=appDataFolder&pageSize=100&fields=files(id,name,modifiedTime)')).json()).files || [];
  let n = 0;
  for (const f of files) {
    if (!/^rattle-.*\.bin$/.test(f.name)) continue;
    if (f.name === myName) myFileId = f.id;
    const snap = await decryptBlob(await (await drive('/drive/v3/files/' + f.id + '?alt=media')).arrayBuffer());
    merge(snap); n++;
  }
  return n;
}
async function push() {
  const blob = await encryptJson(snapshot());
  if (myFileId) {
    await drive('/upload/drive/v3/files/' + myFileId + '?uploadType=media', { method: 'PATCH', headers: { 'Content-Type': 'application/octet-stream' }, body: blob });
  } else {
    const fd = new FormData();
    fd.append('metadata', new Blob([JSON.stringify({ name: myName, parents: ['appDataFolder'] })], { type: 'application/json' }));
    fd.append('file', new Blob([blob], { type: 'application/octet-stream' }));
    myFileId = (await (await drive('/upload/drive/v3/files?uploadType=multipart&fields=id', { method: 'POST', body: fd })).json()).id;
  }
  dirty = false;
}

// ---------- merge (last-writer-wins, tombstones), identical rules to the phone ----------
function merge(s) {
  for (const t of s.tombstones || []) {
    const cur = state.tombstones.get(t.uuid);
    if (!cur || cur.deleted_at < t.deleted_at) state.tombstones.set(t.uuid, t);
  }
  const apply = (map, list) => {
    for (const r of list || []) {
      const dead = state.tombstones.get(r.uuid);
      if (dead && dead.deleted_at >= (r.updated_at || 0)) { map.delete(r.uuid); continue; }
      const cur = map.get(r.uuid);
      if (!cur || (cur.updated_at || 0) < (r.updated_at || 0)) map.set(r.uuid, r);
    }
    for (const [u, r] of map) { const d = state.tombstones.get(u); if (d && d.deleted_at >= (r.updated_at || 0)) map.delete(u); }
  };
  apply(state.expenses, s.expenses); apply(state.income, s.income); apply(state.reminders, s.reminders);
  for (const w of s.wallets || []) if (!state.wallets.find((x) => x.name.toLowerCase() === w.name.toLowerCase())) state.wallets.push(w);
  for (const b of s.budgets || []) if (!state.budgets.find((x) => x.category === b.category)) state.budgets.push(b);
}
function snapshot() {
  return { format: 'rattle-snapshot', version: 1, exported_at: Date.now(), device: 'PC web', device_id: deviceId,
    wallets: state.wallets, budgets: state.budgets, expenses: [...state.expenses.values()], income: [...state.income.values()],
    reminders: [...state.reminders.values()], tombstones: [...state.tombstones.values()] };
}

// ---------- view ----------
const fmt = (v) => '₹' + Number(v).toLocaleString('en-IN', { maximumFractionDigits: 2 });
const esc = (s) => String(s ?? '').replace(/[&<>"']/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
const label = (e) => e.merchant || e.note || CAT_LABEL[e.category] || 'Expense';
function monthBounds(y, m) { return [new Date(y, m, 1).getTime(), new Date(y, m + 1, 1).getTime()]; }
function monthRows() {
  const [a, b] = monthBounds(view.y, view.m), q = view.q.toLowerCase();
  return [...state.expenses.values()].filter((e) => e.ts >= a && e.ts < b && (!view.cat || e.category === view.cat) &&
    (!q || (label(e) + ' ' + (e.note || '') + ' ' + (e.trip || '')).toLowerCase().includes(q))).sort((x, y) => y.ts - x.ts);
}
function render() {
  $('monthTitle').textContent = new Date(view.y, view.m, 1).toLocaleString(undefined, { month: 'long', year: 'numeric' });
  const rows = monthRows();
  const [a, b] = monthBounds(view.y, view.m);
  const inc = [...state.income.values()].filter((i) => i.ts >= a && i.ts < b);
  const spent = rows.reduce((s, e) => s + e.amount, 0), earned = inc.reduce((s, i) => s + i.amount, 0);
  const overall = state.budgets.find((x) => x.category == null || x.category === '');
  const days = new Date(view.y, view.m + 1, 0).getDate();
  const k = [['Spent', fmt(spent)], ['Entries', rows.length], ['Avg / day', fmt(spent / days)]];
  if (earned) k.push(['Income', fmt(earned)], ['Net savings', fmt(earned - spent)]);
  if (overall) k.push(['Budget left', fmt(overall.limit - spent)]);
  $('kpis').innerHTML = k.map(([t, v]) => `<div class="kpi"><small>${t}</small><b>${v}</b></div>`).join('');
  const byCat = {}; rows.forEach((e) => byCat[e.category] = (byCat[e.category] || 0) + e.amount);
  drawDonut($('donut'), byCat);
  const daily = new Array(days).fill(0); rows.forEach((e) => daily[new Date(e.ts).getDate() - 1] += e.amount);
  drawBars($('bars'), daily);
  $('count').textContent = '(' + rows.length + ')';
  const tb = $('tbl').querySelector('tbody');
  tb.innerHTML = inc.map((i) => `<tr data-inc="${esc(i.uuid)}"><td>${new Date(i.ts).toLocaleString()}</td><td class="inc">+ ${esc(i.note || 'Income')}</td><td>Income</td><td>${esc(i.wallet)}</td><td></td><td class="r inc">${fmt(i.amount)}</td><td></td></tr>`).join('') +
    rows.map((e) => `<tr data-id="${esc(e.uuid)}"><td>${new Date(e.ts).toLocaleString()}</td><td>${esc(label(e))}</td><td><span class="dot" style="background:${CAT_COLOR[e.category] || '#888'}"></span>${CAT_LABEL[e.category] || esc(e.category)}</td><td>${esc(e.wallet)}</td><td>${e.trip ? '#' + esc(e.trip) : ''}</td><td class="r">${fmt(e.amount)}</td><td>✎</td></tr>`).join('');
  $('status').textContent = dirty ? 'Unsaved changes — click "Save to Drive".' : '';
}
function drawDonut(cv, data) {
  const c = cv.getContext('2d'), W = cv.width, H = cv.height; c.clearRect(0, 0, W, H);
  const ents = Object.entries(data).sort((a, b) => b[1] - a[1]), tot = ents.reduce((s, [, v]) => s + v, 0);
  let a0 = -Math.PI / 2; const cx = 120, cy = H / 2, r = 100;
  for (const [k, v] of ents) { const a1 = a0 + (tot ? v / tot * Math.PI * 2 : 0); c.beginPath(); c.moveTo(cx, cy); c.arc(cx, cy, r, a0, a1); c.fillStyle = CAT_COLOR[k] || '#888'; c.fill(); a0 = a1; }
  c.beginPath(); c.arc(cx, cy, r * 0.55, 0, Math.PI * 2); c.fillStyle = getComputedStyle(document.body).getPropertyValue('--card') || '#16223A'; c.fill();
  c.fillStyle = '#F5EFE0'; c.font = 'bold 15px Segoe UI'; c.textAlign = 'center'; c.fillText(fmt(tot), cx, cy + 5); c.textAlign = 'left';
  ents.slice(0, 8).forEach(([k, v], i) => { c.fillStyle = CAT_COLOR[k] || '#888'; c.fillRect(250, 30 + i * 26, 12, 12); c.fillStyle = '#F5EFE0'; c.font = '13px Segoe UI'; c.fillText(`${CAT_LABEL[k] || k}  ${fmt(v)}  ${tot ? Math.round(v / tot * 100) : 0}%`, 270, 41 + i * 26); });
  if (!ents.length) { c.fillStyle = '#B8B2A3'; c.fillText('No spending', 250, 40); }
}
function drawBars(cv, d) {
  const c = cv.getContext('2d'), W = cv.width, H = cv.height; c.clearRect(0, 0, W, H);
  const max = Math.max(1, ...d), L = 50, B = H - 24, bw = (W - L - 10) / d.length;
  c.strokeStyle = '#2c3b5c'; c.fillStyle = '#B8B2A3'; c.font = '11px Segoe UI';
  for (let g = 0; g <= 4; g++) { const y = B - (B - 10) * g / 4; c.beginPath(); c.moveTo(L, y); c.lineTo(W, y); c.stroke(); c.fillText(Math.round(max * g / 4).toLocaleString('en-IN'), 2, y + 4); }
  d.forEach((v, i) => { const h = (B - 10) * v / max; c.fillStyle = '#C5A059'; c.fillRect(L + i * bw + 2, B - h, bw - 4, h); if (i % 3 === 0) { c.fillStyle = '#B8B2A3'; c.fillText(i + 1, L + i * bw + 2, H - 8); } });
}

// ---------- editing ----------
let editing = null;
function openEditor(e, isIncome) {
  editing = { e, isIncome };
  $('dlgTitle').textContent = isIncome ? 'Income' : (e ? 'Edit expense' : 'New expense');
  ['fCat', 'fCatL', 'fTrip', 'fTripL'].forEach((id) => $(id).hidden = isIncome);
  $('fAmount').value = e ? e.amount : '';
  $('fNote').value = e ? (isIncome ? e.note : label(e)) : '';
  $('fCat').value = e ? e.category : 'FOOD';
  $('fWallet').value = e ? e.wallet || '' : (state.wallets.find((w) => w.is_default) || state.wallets[0] || { name: 'Cash' }).name;
  const d = new Date(e ? e.ts : Date.now()); d.setMinutes(d.getMinutes() - d.getTimezoneOffset());
  $('fDate').value = d.toISOString().slice(0, 16);
  $('fTrip').value = e ? e.trip || '' : '';
  $('fDelete').hidden = !e;
  $('dlg').showModal();
}
$('dlg').addEventListener('close', () => {
  const act = $('dlg').returnValue; if (!editing || act === 'cancel') return;
  const { e, isIncome } = editing, now = Date.now(), map = isIncome ? state.income : state.expenses;
  if (act === 'delete' && e) { map.delete(e.uuid); state.tombstones.set(e.uuid, { uuid: e.uuid, kind: isIncome ? 'income' : 'expense', deleted_at: now }); }
  else if (act === 'ok') {
    const amount = parseFloat($('fAmount').value); if (!(amount > 0)) return;
    const r = e ? { ...e } : { uuid: crypto.randomUUID(), currency: '₹', source: 'PC', split: '' };
    r.amount = amount; r.wallet = $('fWallet').value.trim(); r.ts = new Date($('fDate').value).getTime(); r.updated_at = now;
    if (isIncome) r.note = $('fNote').value.trim();
    else { if (r.merchant) r.merchant = $('fNote').value.trim(); else r.note = $('fNote').value.trim(); r.category = $('fCat').value; r.trip = $('fTrip').value.trim(); }
    map.set(r.uuid, r);
  }
  dirty = true; render();
});

// ---------- export ----------
function csvCell(s) { s = String(s ?? ''); if (/^[=+\-@\t\r]/.test(s)) s = "'" + s; return '"' + s.replace(/"/g, '""') + '"'; }
function exportCsv() {
  const rows = monthRows(), lines = ['Date,Amount,Category,Wallet,Merchant/Note,Trip,ID'];
  rows.forEach((e) => lines.push([new Date(e.ts).toISOString(), e.amount, e.category, e.wallet, label(e), e.trip, e.uuid].map((v, i) => i === 1 ? v : csvCell(v)).join(',')));
  const a = document.createElement('a'); a.href = URL.createObjectURL(new Blob(['﻿' + lines.join('\n')], { type: 'text/csv' }));
  a.download = `Rattle_${view.y}-${String(view.m + 1).padStart(2, '0')}.csv`; a.click(); URL.revokeObjectURL(a.href);
}
function printPdf() {
  const rows = monthRows(), title = $('monthTitle').textContent, spent = rows.reduce((s, e) => s + e.amount, 0);
  $('print').innerHTML = `<h1>⚡ Rattle — Monthly report · ${esc(title)}</h1>
    <div><span class="k">Spent <b>${fmt(spent)}</b></span><span class="k">Entries <b>${rows.length}</b></span></div>
    <h3>Spending by category</h3><img src="${$('donut').toDataURL()}"><h3>Daily spending</h3><img src="${$('bars').toDataURL()}">
    <h3>Transactions</h3><table><tr><th>Date</th><th>Merchant / note</th><th>Category</th><th>Wallet</th><th style="text-align:right">Amount</th></tr>
    ${rows.map((e) => `<tr><td>${new Date(e.ts).toLocaleDateString()}</td><td>${esc(label(e))}</td><td>${CAT_LABEL[e.category] || ''}</td><td>${esc(e.wallet)}</td><td style="text-align:right">${fmt(e.amount)}</td></tr>`).join('')}</table>
    <p class="foot">Private report generated on your PC · Rattle by Yeshwanth Kumar Domala (DYK) · © 2026</p>`;
  window.print();
}

// ---------- wiring ----------
CATS.forEach((c) => { $('fCat').add(new Option(CAT_LABEL[c], c)); });
$('catFilter').add(new Option('All categories', '')); CATS.forEach((c) => $('catFilter').add(new Option(CAT_LABEL[c], c)));
$('clientId').value = localStorage.getItem('rattle_client_id') || (window.RATTLE_CLIENT_ID || '');
$('go').onclick = async () => {
  const cid = $('clientId').value.trim(); password = $('pw').value;
  if (!cid || password.length < 10) { $('loginMsg').textContent = 'Enter the client ID and your sync password (10+ characters).'; return; }
  localStorage.setItem('rattle_client_id', cid);
  try {
    $('loginMsg').textContent = 'Signing in…';
    token = await signIn(cid);
    $('loginMsg').textContent = 'Downloading & decrypting…';
    const n = await pull();
    $('login').hidden = true; $('app').hidden = false;
    $('who').textContent = n + ' device file(s) · ' + state.expenses.size + ' expenses';
    const ws = $('wallets'); state.wallets.forEach((w) => ws.append(new Option(w.name)));
    render();
  } catch (e) { $('loginMsg').textContent = '⚠ ' + e.message; }
};
$('prev').onclick = () => { if (--view.m < 0) { view.m = 11; view.y--; } render(); };
$('next').onclick = () => { if (++view.m > 11) { view.m = 0; view.y++; } render(); };
$('search').oninput = (e) => { view.q = e.target.value; render(); };
$('catFilter').onchange = (e) => { view.cat = e.target.value; render(); };
$('add').onclick = () => openEditor(null, false);
$('addInc').onclick = () => openEditor(null, true);
$('csv').onclick = exportCsv;
$('pdf').onclick = printPdf;
$('save').onclick = async () => { $('status').textContent = 'Encrypting & saving…'; try { await push(); $('status').textContent = 'Saved to your Drive ✓ — phones pick it up on their next sync.'; } catch (e) { $('status').textContent = '⚠ ' + e.message; } };
$('tbl').onclick = (ev) => {
  const tr = ev.target.closest('tr'); if (!tr) return;
  if (tr.dataset.id) openEditor(state.expenses.get(tr.dataset.id), false);
  else if (tr.dataset.inc) openEditor(state.income.get(tr.dataset.inc), true);
};
window.addEventListener('beforeunload', (e) => { if (dirty) { e.preventDefault(); e.returnValue = ''; } });
if ('serviceWorker' in navigator) navigator.serviceWorker.register('sw.js').catch(() => {});
