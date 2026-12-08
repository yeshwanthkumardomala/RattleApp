// Proves the PC web app (docs/app.js) and the phone (Crypto.java + Backup gzip) read each other's files.
// Needs compiled Rattle+ classes; run through tests/run_all.sh.
const fs = require("fs"), path = require("path"), os = require("os"), { execFileSync } = require("child_process");
const CP = process.env.RATTLE_TEST_CP;
if (!CP) { console.log("set RATTLE_TEST_CP (see tests/run_all.sh)"); process.exit(2); }

// Pull the crypto block out of the real web app source, so the test follows any future change.
const src = fs.readFileSync(path.join(__dirname, "..", "docs", "app.js"), "utf8");
const start = src.indexOf("async function deriveKey"), end = src.indexOf("// ---------- Google sign-in");
const ITER = Number(/const ITER = (\d+)/.exec(src)[1]);
let password = null;
const web = new Function("ITER", "getPw", src.slice(start, end).replace(/\bpassword\b(?![^']*'\))/g, "getPw()") +
  "; return { decryptBlob, encryptJson };")(ITER, () => password);

const java = (...args) => execFileSync("java", ["-cp", CP, "CryptoInterop", ...args], { encoding: "utf8", env: { ...process.env, LC_ALL: "C.UTF-8" }, stdio: ["ignore", "pipe", "ignore"] });
const tmp = fs.mkdtempSync(path.join(os.tmpdir(), "rattle-crypto-"));
let pass = 0, fail = 0;
const check = (n, ok) => { if (ok) pass++; else { fail++; console.log("FAIL: " + n); } };

(async () => {
  const snap = { format: "rattle-snapshot", version: 1, device: "Moto Edge", expenses: [
    { uuid: "a1", amount: 120.5, category: "FOOD", wallet: "Cash", merchant: "", note: "lunch ₹ చాయ్ चाय", ts: 1765180800000, updated_at: 5 }],
    tombstones: [{ uuid: "z9", kind: "expense", deleted_at: 7 }] };
  const pw = "correct horse ⚡ 12";

  // phone -> PC
  fs.writeFileSync(path.join(tmp, "plain.json"), JSON.stringify(snap));
  java("encrypt", path.join(tmp, "plain.json"), pw, path.join(tmp, "phone.bin"));
  password = pw;
  const got = await web.decryptBlob(fs.readFileSync(path.join(tmp, "phone.bin")));
  check("web app decrypts phone file", JSON.stringify(got) === JSON.stringify(snap));
  password = "wrong";
  let msg = ""; try { await web.decryptBlob(fs.readFileSync(path.join(tmp, "phone.bin"))); } catch (e) { msg = e.message; }
  check("web app reports wrong password", msg === "Wrong sync password");

  // PC -> phone
  password = pw;
  fs.writeFileSync(path.join(tmp, "web.bin"), await web.encryptJson(snap));
  const back = java("decrypt", path.join(tmp, "web.bin"), pw);
  check("phone decrypts web app file", back === JSON.stringify(snap));
  check("phone reports wrong password", java("decrypt", path.join(tmp, "web.bin"), "nope") === "WRONG_PASSWORD");

  const b = fs.readFileSync(path.join(tmp, "web.bin"));
  check("web file header is RTL1 + salt + iv", b.slice(0, 4).toString() === "RTL1" && b.length > 32 + 16);

  console.log(`PASS ${pass} / FAIL ${fail}`);
  fs.rmSync(tmp, { recursive: true, force: true });
  process.exit(fail ? 1 : 0);
})().catch((e) => { console.log("ERROR", e); process.exit(1); });
