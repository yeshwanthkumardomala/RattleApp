"""Opens Rattle+ CSV and Excel exports with real readers (csv module, openpyxl).
Usage: python3 tests/check_exports.py DIR   (DIR holds export.csv/export.xlsx from test/ExportFiles.java)"""
import csv, sys, io
import openpyxl

d = sys.argv[1]; ok = bad = 0
def check(name, cond):
    global ok, bad
    if cond: ok += 1
    else: bad += 1; print("FAIL:", name)

raw = open(f"{d}/export.csv", "rb").read()
check("csv starts with UTF-8 BOM", raw.startswith(b"\xef\xbb\xbf"))
rows = list(csv.reader(io.StringIO(raw.decode("utf-8-sig"))))
check("csv header", rows[0] == ["Date", "Amount", "Currency", "Category", "Wallet", "Merchant", "Note", "Trip", "Split", "ID"])
check("csv 4 data rows", len(rows) == 5)
check("csv quotes and commas survive", rows[1][6] == 'lunch, "dosa"')
check("csv formula neutralised", rows[3][5].startswith("'=") and rows[3][6] == "'@cmd")
check("csv Telugu/Hindi text", rows[4][6] == "చాయ్ / चाय")
check("csv amount numeric", float(rows[2][1]) == 1250.5)
check("csv local date (IST)", rows[1][0] == "2026-12-01 13:00")

wb = openpyxl.load_workbook(f"{d}/export.xlsx")
check("xlsx sheets", wb.sheetnames == ["Summary", "Transactions", "Income"])
tx = list(wb["Transactions"].iter_rows(values_only=True))
check("xlsx tx rows", len(tx) == 5)
check("xlsx amount is a number", isinstance(tx[2][1], (int, float)) and tx[2][1] == 1250.5)
check("xlsx formula stored as text", tx[3][4].startswith("'=") and wb["Transactions"]["E4"].data_type != "f")
check("xlsx split text", tx[3][6] == "Ravi:300, Sita:200")
check("xlsx Indian scripts", tx[4][4] == "చాయ్ / चाय")
s = {r[0]: r for r in wb["Summary"].iter_rows(values_only=True)}
check("summary total", s["TOTAL"][1] == round(120 + 1250.5 + 999 + 80, 2))
check("summary income + savings", s["Income"][1] == 50000 and s["Net savings"][1] == round(50000 - 2449.5, 2))
check("summary top category first", list(s)[1] == "Transport")
share = sum(r[2] for k, r in s.items() if k not in ("Category", "TOTAL", "Income", "Net savings"))
check("summary shares add to ~100%", abs(share - 100) < 0.05)
inc = list(wb["Income"].iter_rows(values_only=True))
check("income sheet", inc[1][1] == 50000 and inc[1][2] == "Salary")
print(f"PASS {ok} / FAIL {bad}")
sys.exit(1 if bad else 0)
