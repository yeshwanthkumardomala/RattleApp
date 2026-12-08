// Tests the PC web app's sync merge rules (taken from docs/app.js), which must match Snapshot.merge on the phone:
// newest updated_at wins, a deletion (tombstone) beats any edit made before it, wallets/budgets only fill gaps.
const fs = require("fs"), path = require("path");
const src = fs.readFileSync(path.join(__dirname, "..", "docs", "app.js"), "utf8");
const body = src.slice(src.indexOf("function merge(s)"), src.indexOf("function snapshot()"));
const fresh = () => ({ wallets: [], budgets: [], expenses: new Map(), income: new Map(), reminders: new Map(), tombstones: new Map() });
const mergeInto = (state, snap) => new Function("state", "s", body + "; merge(s);")(state, snap);

let pass = 0, fail = 0;
const check = (n, ok) => { if (ok) pass++; else { fail++; console.log("FAIL: " + n); } };
const ex = (uuid, amount, updated_at) => ({ uuid, amount, category: "FOOD", wallet: "Cash", ts: 1, updated_at });

let st = fresh();
mergeInto(st, { expenses: [ex("a", 100, 10)], wallets: [{ name: "Cash" }], budgets: [{ category: null, limit: 5000 }] });
check("adds new expense", st.expenses.get("a").amount === 100);
mergeInto(st, { expenses: [ex("a", 150, 20)] });
check("newer edit wins", st.expenses.get("a").amount === 150);
mergeInto(st, { expenses: [ex("a", 90, 15)] });
check("older edit ignored", st.expenses.get("a").amount === 150);
mergeInto(st, { tombstones: [{ uuid: "a", kind: "expense", deleted_at: 18 }] });
check("delete older than last edit does not remove", st.expenses.has("a"));
mergeInto(st, { tombstones: [{ uuid: "a", kind: "expense", deleted_at: 25 }] });
check("newer delete removes", !st.expenses.has("a"));
mergeInto(st, { expenses: [ex("a", 150, 20)] });
check("deleted entry does not come back from an old copy", !st.expenses.has("a"));
mergeInto(st, { expenses: [ex("a", 200, 30)] });
check("edit after delete revives (same as phone)", st.expenses.get("a").amount === 200);
mergeInto(st, { wallets: [{ name: "cash" }, { name: "HDFC" }], budgets: [{ category: null, limit: 9999 }, { category: "FOOD", limit: 3000 }] });
check("wallet names deduped ignoring case", st.wallets.length === 2);
check("budgets fill gaps only", st.budgets.find((b) => b.category == null).limit === 5000 && st.budgets.length === 2);
mergeInto(st, { income: [{ uuid: "i1", amount: 50000, updated_at: 3 }], reminders: [{ uuid: "r1", name: "Rent", updated_at: 4 }] });
check("income + reminders merge", st.income.has("i1") && st.reminders.has("r1"));

// Two devices end up identical whichever order they merge in.
const A = { expenses: [ex("x", 1, 5), ex("y", 2, 9)], tombstones: [{ uuid: "z", kind: "expense", deleted_at: 7 }] };
const B = { expenses: [ex("x", 3, 6), ex("z", 4, 6)], tombstones: [{ uuid: "y", kind: "expense", deleted_at: 8 }] };
const s1 = fresh(); mergeInto(s1, A); mergeInto(s1, B);
const s2 = fresh(); mergeInto(s2, B); mergeInto(s2, A);
const dump = (s) => JSON.stringify([...s.expenses.values()].sort((p, q) => p.uuid < q.uuid ? -1 : 1));
check("merge order does not matter", dump(s1) === dump(s2));
check("expected survivors", dump(s1) === JSON.stringify([ex("x", 3, 6), ex("y", 2, 9)]));

console.log(`PASS ${pass} / FAIL ${fail}`);
process.exit(fail ? 1 : 0);
