// Runs google_sheets_code.js against a fake Apps Script environment.
// Usage: node tests/sheets_script.test.js
const fs = require("fs"), path = require("path"), vm = require("vm");
const src = fs.readFileSync(path.join(__dirname, "..", "google_sheets_code.js"), "utf8");

function makeEnv(secret) {
  const sheets = {};
  function Sheet(name) {
    const rows = [];
    const self = {
      rows, name,
      appendRow: r => rows.push(r.slice()),
      getLastRow: () => rows.length,
      deleteRow: n => rows.splice(n - 1, 1),
      getRange: (r, c, nr, nc) => ({
        setValues: v => { for (let i = 0; i < v.length; i++) { rows[r - 1 + i] = rows[r - 1 + i] || []; for (let j = 0; j < v[i].length; j++) rows[r - 1 + i][c - 1 + j] = v[i][j]; } },
        getValues: () => { const out = []; for (let i = 0; i < (nr || 1); i++) { const row = rows[r - 1 + i] || []; out.push(row.slice(c - 1, c - 1 + (nc || 1))); } return out; },
        setBackground() {}, setFontColor() {}, setFontWeight() {}, setFontSize() {}, setFontFamily() {}, setNumberFormat() {}
      }),
      setColumnWidth() {}, setFrozenRows() {}
    };
    return self;
  }
  const ctx = {
    SpreadsheetApp: { getActiveSpreadsheet: () => ({ getSheetByName: n => sheets[n] || null, insertSheet: n => (sheets[n] = Sheet(n)) }) },
    LockService: { getScriptLock: () => ({ tryLock: () => true, releaseLock() {} }) },
    ContentService: { MimeType: { JSON: "json" }, createTextOutput: t => ({ text: t, setMimeType() { return this; } }) },
    Session: { getScriptTimeZone: () => "UTC" },
    Utilities: { formatDate: (d, tz, f) => f === "yyyy-MM-dd" ? d.toISOString().slice(0, 10) : d.toISOString().slice(11, 19) },
    Date, JSON, String, parseFloat, isNaN, Array
  };
  vm.createContext(ctx);
  vm.runInContext(src.replace('var RATTLE_SECRET = "";', `var RATTLE_SECRET = ${JSON.stringify(secret)};`), ctx);
  const post = (body, key) => JSON.parse(ctx.doPost({ parameter: { key }, postData: { contents: JSON.stringify(body) } }).text);
  return { post, sheets };
}

let pass = 0, fail = 0;
const check = (name, ok) => { if (ok) pass++; else { fail++; console.log("FAIL: " + name); } };

const K = "s3cret";
const { post, sheets } = makeEnv(K);
const rows = () => sheets["Rattle Expenses"].rows;

check("rejects missing key", post({ amount: 1 }, "").status === "error");
check("single add", post({ id: 7, amount: 120, category: "FOOD", wallet: "Cash", note: "lunch", date: "2026-12-01T13:00:00Z" }, K).count === 1);
post({ expenses: [{ id: 8, amount: 50, category: "TRAVEL", note: "bus" }, { id: 9, amount: 999, category: "SHOP", note: "=IMPORTXML(1)" }] }, K);
check("batch add -> 3 data rows", rows().length === 4);
check("formula-safe note", rows()[3][5] === "'=IMPORTXML(1)");

let r = post({ action: "upsert", id: 8, amount: 75, category: "TRAVEL", wallet: "UPI", note: "auto", date: "2026-12-02T09:30:00Z" }, K);
check("upsert existing -> updated", r.result === "updated");
check("upsert did not add a row", rows().length === 4);
check("upsert changed amount", rows()[2][2] === 75 && rows()[2][4] === "UPI" && rows()[2][0] === "2026-12-02");

r = post({ action: "upsert", id: 42, amount: 10, category: "OTHER", note: "new" }, K);
check("upsert unknown -> appended", r.result === "appended" && rows().length === 5);

rows()[1][6] = "'7"; // a string id with quote prefix still matches
r = post({ action: "delete", id: 7 }, K);
check("delete -> deleted", r.result === "deleted" && rows().length === 4 && !rows().some(x => String(x[6]).replace(/^'/, "") === "7"));
check("delete missing -> not_found", post({ action: "delete", id: 7 }, K).result === "not_found");
check("action without id -> missing_id", post({ action: "upsert", amount: 1 }, K).result === "missing_id");
check("unauthorized action rejected", post({ action: "delete", id: 8 }, "wrong").status === "error" && rows().length === 4);

post({ type: "WIN", content: "shipped", isCompleted: true }, K);
check("journal single add", sheets["Rattle Journal"].rows.length === 2);
const before = rows().length;
post({ expenses: [{ id: 50, amount: 1 }], content: "x" }, K);
check("batch with stray content does not add a journal row", sheets["Rattle Journal"].rows.length === 2 && rows().length === before + 1);

console.log(`PASS ${pass} / FAIL ${fail}`);
process.exit(fail ? 1 : 0);
