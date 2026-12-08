package com.rattle.ext;

import android.content.Context;
import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.text.SimpleDateFormat;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/** CSV (formula-injection safe) and a dependency-free .xlsx writer. */
public final class Exporter {
    static final SimpleDateFormat DF = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US);

    /** Cells starting with = + - @ tab/CR are treated as formulas by spreadsheet apps. */
    public static String safe(String s) {
        if (s == null) return "";
        if (!s.isEmpty() && "=+-@\t\r".indexOf(s.charAt(0)) >= 0) return "'" + s;
        return s;
    }

    static String csvCell(String s) {
        s = safe(s);
        return "\"" + s.replace("\"", "\"\"") + "\"";
    }

    public static File csv(Context c, List<Db.Expense> l) {
        try {
            File f = out(c, "Rattle_" + System.currentTimeMillis() + ".csv");
            FileOutputStream o = new FileOutputStream(f);
            writeCsv(o, l);
            o.close();
            return f;
        } catch (Exception e) { throw new RuntimeException(e); }
    }

    /** CSV body (UTF-8 with BOM so Excel shows ₹ and Indian scripts). Pure: no Android calls. */
    public static void writeCsv(java.io.OutputStream os, List<Db.Expense> l) throws java.io.IOException {
        Writer w = new OutputStreamWriter(os, "UTF-8");
        w.write('\uFEFF');
        w.write("Date,Amount,Currency,Category,Wallet,Merchant,Note,Trip,Split,ID\n");
        for (Db.Expense e : l)
            w.write(csvCell(DF.format(e.ts)) + "," + e.amount + "," + csvCell(e.currency) + "," + csvCell(e.category) + "," + csvCell(e.walletName) + ","
                    + csvCell(e.merchant) + "," + csvCell(e.note) + "," + csvCell(e.trip) + "," + csvCell(Splits.toText(e.split)) + "," + csvCell(e.uuid) + "\n");
        w.flush();
    }

    static File out(Context c, String name) { File d = new File(c.getCacheDir(), "plus"); d.mkdirs(); return new File(d, name); }

    static String x(String s) {
        if (s == null) return "";
        StringBuilder b = new StringBuilder();
        for (char ch : s.toCharArray()) {
            if (ch == '<') b.append("&lt;"); else if (ch == '>') b.append("&gt;"); else if (ch == '&') b.append("&amp;"); else if (ch == '"') b.append("&quot;");
            else if (ch >= 0x20 || ch == '\t' || ch == '\n') b.append(ch);
        }
        return b.toString();
    }

    static String col(int i) { StringBuilder s = new StringBuilder(); i++; while (i > 0) { int r = (i - 1) % 26; s.insert(0, (char) ('A' + r)); i = (i - 1) / 26; } return s.toString(); }

    /** One sheet as XML. Rows of objects: Number -> numeric cell, else inline string. Row 1 bold header style. */
    static String sheet(List<Object[]> rows, int[] widths) {
        StringBuilder b = new StringBuilder("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?><worksheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\"><sheetViews><sheetView workbookViewId=\"0\"><pane ySplit=\"1\" topLeftCell=\"A2\" activePane=\"bottomLeft\" state=\"frozen\"/></sheetView></sheetViews><cols>");
        for (int i = 0; i < widths.length; i++) b.append("<col min=\"").append(i + 1).append("\" max=\"").append(i + 1).append("\" width=\"").append(widths[i]).append("\" customWidth=\"1\"/>");
        b.append("</cols><sheetData>");
        for (int r = 0; r < rows.size(); r++) {
            b.append("<row r=\"").append(r + 1).append("\">");
            Object[] row = rows.get(r);
            for (int ci = 0; ci < row.length; ci++) {
                String ref = col(ci) + (r + 1);
                Object v = row[ci];
                if (v instanceof Number) b.append("<c r=\"").append(ref).append("\" s=\"2\"><v>").append(v).append("</v></c>");
                else b.append("<c r=\"").append(ref).append("\" t=\"inlineStr\"").append(r == 0 ? " s=\"1\"" : "").append("><is><t>").append(x(safe(v == null ? "" : v.toString()))).append("</t></is></c>");
            }
            b.append("</row>");
        }
        return b.append("</sheetData></worksheet>").toString();
    }

    public static File xlsx(Context c, List<Db.Expense> l, List<Db.Income> inc) {
        try {
            File f = out(c, "Rattle_" + System.currentTimeMillis() + ".xlsx");
            FileOutputStream o = new FileOutputStream(f);
            writeXlsx(o, l, inc);
            o.close();
            return f;
        } catch (Exception e) { throw new RuntimeException(e); }
    }

    /** Builds the three sheets (Summary, Transactions, Income) for a month. Pure: no Android calls. */
    public static void writeXlsx(java.io.OutputStream os, List<Db.Expense> l, List<Db.Income> inc) throws java.io.IOException {
        java.util.ArrayList<Object[]> tx = new java.util.ArrayList<>();
        tx.add(new Object[]{"Date", "Amount (₹)", "Category", "Wallet", "Merchant / Note", "Trip", "Split", "ID"});
        for (Db.Expense e : l) tx.add(new Object[]{DF.format(e.ts), e.amount, Cat.label(e.category), e.walletName, e.label(), e.trip, Splits.toText(e.split), e.uuid});
        java.util.ArrayList<Object[]> sum = new java.util.ArrayList<>();
        sum.add(new Object[]{"Category", "Total (₹)", "Share %"});
        double tot = Report.total(l);
        for (Map.Entry<String, Double> e : Report.byCategory(l).entrySet()) sum.add(new Object[]{Cat.label(e.getKey()), round(e.getValue()), round(tot > 0 ? e.getValue() / tot * 100 : 0)});
        sum.add(new Object[]{"TOTAL", round(tot), 100});
        double earned = 0; for (Db.Income i : inc) earned += i.amount;
        if (earned > 0) { sum.add(new Object[]{"Income", round(earned), ""}); sum.add(new Object[]{"Net savings", round(earned - tot), ""}); }
        java.util.ArrayList<Object[]> inr = new java.util.ArrayList<>();
        inr.add(new Object[]{"Date", "Amount (₹)", "Source"});
        for (Db.Income i : inc) inr.add(new Object[]{DF.format(i.ts), i.amount, i.note});
        writeXlsx(os, sum, tx, inr);
    }

    static void writeXlsx(java.io.OutputStream os, List<Object[]> sum, List<Object[]> tx, List<Object[]> inr) throws java.io.IOException {
            ZipOutputStream z = new ZipOutputStream(os);
            put(z, "[Content_Types].xml", "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?><Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\"><Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/><Default Extension=\"xml\" ContentType=\"application/xml\"/><Override PartName=\"/xl/workbook.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml\"/><Override PartName=\"/xl/styles.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml\"/><Override PartName=\"/xl/worksheets/sheet1.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml\"/><Override PartName=\"/xl/worksheets/sheet2.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml\"/><Override PartName=\"/xl/worksheets/sheet3.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml\"/></Types>");
            put(z, "_rels/.rels", "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?><Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\"><Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument\" Target=\"xl/workbook.xml\"/></Relationships>");
            put(z, "xl/workbook.xml", "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?><workbook xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\" xmlns:r=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships\"><sheets><sheet name=\"Summary\" sheetId=\"1\" r:id=\"rId1\"/><sheet name=\"Transactions\" sheetId=\"2\" r:id=\"rId2\"/><sheet name=\"Income\" sheetId=\"3\" r:id=\"rId3\"/></sheets></workbook>");
            put(z, "xl/_rels/workbook.xml.rels", "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?><Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\"><Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet\" Target=\"worksheets/sheet1.xml\"/><Relationship Id=\"rId2\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet\" Target=\"worksheets/sheet2.xml\"/><Relationship Id=\"rId3\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet\" Target=\"worksheets/sheet3.xml\"/><Relationship Id=\"rId4\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles\" Target=\"styles.xml\"/></Relationships>");
            put(z, "xl/styles.xml", "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?><styleSheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\"><numFmts count=\"1\"><numFmt numFmtId=\"164\" formatCode=\"#,##0.00\"/></numFmts><fonts count=\"2\"><font><sz val=\"11\"/><name val=\"Calibri\"/></font><font><b/><sz val=\"11\"/><color rgb=\"FFC5A059\"/><name val=\"Calibri\"/></font></fonts><fills count=\"3\"><fill><patternFill patternType=\"none\"/></fill><fill><patternFill patternType=\"gray125\"/></fill><fill><patternFill patternType=\"solid\"><fgColor rgb=\"FF0B1320\"/></patternFill></fill></fills><borders count=\"1\"><border/></borders><cellStyleXfs count=\"1\"><xf/></cellStyleXfs><cellXfs count=\"3\"><xf/><xf fontId=\"1\" fillId=\"2\" applyFont=\"1\" applyFill=\"1\"/><xf numFmtId=\"164\" applyNumberFormat=\"1\"/></cellXfs><cellStyles count=\"1\"><cellStyle name=\"Normal\" xfId=\"0\" builtinId=\"0\"/></cellStyles></styleSheet>");
            put(z, "xl/worksheets/sheet1.xml", sheet(sum, new int[]{24, 16, 12}));
            put(z, "xl/worksheets/sheet2.xml", sheet(tx, new int[]{18, 14, 14, 14, 34, 14, 22, 38}));
            put(z, "xl/worksheets/sheet3.xml", sheet(inr, new int[]{18, 14, 30}));
            z.finish();
    }

    static double round(double v) { return Math.round(v * 100) / 100.0; }

    static void put(ZipOutputStream z, String name, String body) throws java.io.IOException {
        z.putNextEntry(new ZipEntry(name)); z.write(body.getBytes("UTF-8")); z.closeEntry();
    }
}
