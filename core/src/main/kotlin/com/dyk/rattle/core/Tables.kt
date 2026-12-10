package com.dyk.rattle.core

import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** A sheet of rows; numbers become numeric cells, everything else text. Row 0 is the header. */
data class Sheet(val name: String, val rows: List<List<Any?>>, val widths: List<Int>)

/** Formula-injection-safe CSV and a dependency-free .xlsx writer (opens in Excel, Google Sheets, LibreOffice). */
object Tables {
    /** Cells starting with = + - @ tab or CR are run as formulas by spreadsheet apps: prefix them with '. */
    fun safe(s: String?): String {
        if (s == null) return ""
        return if (s.isNotEmpty() && s[0] in "=+-@\t\r") "'$s" else s
    }

    fun csvCell(v: Any?): String = when (v) {
        null -> ""
        is Number -> v.toString()
        else -> "\"" + safe(v.toString()).replace("\"", "\"\"") + "\""
    }

    fun csv(out: OutputStream, rows: List<List<Any?>>) {
        val w = out.writer(Charsets.UTF_8)
        w.write("﻿") // BOM so Excel reads ₹ and Indian names correctly
        rows.forEach { r -> w.write(r.joinToString(",") { csvCell(it) }); w.write("\r\n") }
        w.flush()
    }

    private fun x(s: String) = buildString {
        for (ch in s) when {
            ch == '<' -> append("&lt;"); ch == '>' -> append("&gt;"); ch == '&' -> append("&amp;"); ch == '"' -> append("&quot;")
            ch.code >= 0x20 || ch == '\t' || ch == '\n' -> append(ch)
        }
    }

    internal fun col(i: Int): String { var n = i + 1; val s = StringBuilder(); while (n > 0) { val r = (n - 1) % 26; s.insert(0, ('A' + r)); n = (n - 1) / 26 }; return s.toString() }

    private fun sheetXml(sh: Sheet): String {
        val b = StringBuilder("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?><worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetViews><sheetView workbookViewId="0"><pane ySplit="1" topLeftCell="A2" activePane="bottomLeft" state="frozen"/></sheetView></sheetViews><cols>""")
        sh.widths.forEachIndexed { i, w -> b.append("""<col min="${i + 1}" max="${i + 1}" width="$w" customWidth="1"/>""") }
        b.append("</cols><sheetData>")
        sh.rows.forEachIndexed { r, row ->
            b.append("""<row r="${r + 1}">""")
            row.forEachIndexed { c, v ->
                val ref = col(c) + (r + 1)
                if (v is Number && r > 0) b.append("""<c r="$ref" s="2"><v>$v</v></c>""")
                else b.append("""<c r="$ref" t="inlineStr"${if (r == 0) " s=\"1\"" else ""}><is><t>${x(safe(v?.toString() ?: ""))}</t></is></c>""")
            }
            b.append("</row>")
        }
        return b.append("</sheetData></worksheet>").toString()
    }

    fun xlsx(out: OutputStream, sheets: List<Sheet>) {
        val z = ZipOutputStream(out)
        fun put(name: String, body: String) { z.putNextEntry(ZipEntry(name)); z.write(body.toByteArray(Charsets.UTF_8)); z.closeEntry() }
        val overrides = sheets.indices.joinToString("") { """<Override PartName="/xl/worksheets/sheet${it + 1}.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>""" }
        put("[Content_Types].xml", """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types"><Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/><Default Extension="xml" ContentType="application/xml"/><Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/><Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>$overrides</Types>""")
        put("_rels/.rels", """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/></Relationships>""")
        val sheetTags = sheets.withIndex().joinToString("") { (i, s) -> """<sheet name="${x(s.name.take(31))}" sheetId="${i + 1}" r:id="rId${i + 1}"/>""" }
        put("xl/workbook.xml", """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"><sheets>$sheetTags</sheets></workbook>""")
        val rels = sheets.indices.joinToString("") { """<Relationship Id="rId${it + 1}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet${it + 1}.xml"/>""" } +
            """<Relationship Id="rId${sheets.size + 1}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>"""
        put("xl/_rels/workbook.xml.rels", """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">$rels</Relationships>""")
        put("xl/styles.xml", """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><numFmts count="1"><numFmt numFmtId="164" formatCode="#,##0.00"/></numFmts><fonts count="2"><font><sz val="11"/><name val="Calibri"/></font><font><b/><sz val="11"/><color rgb="FFFFFFFF"/><name val="Calibri"/></font></fonts><fills count="3"><fill><patternFill patternType="none"/></fill><fill><patternFill patternType="gray125"/></fill><fill><patternFill patternType="solid"><fgColor rgb="FF10483B"/></patternFill></fill></fills><borders count="1"><border/></borders><cellStyleXfs count="1"><xf/></cellStyleXfs><cellXfs count="3"><xf/><xf fontId="1" fillId="2" applyFont="1" applyFill="1"/><xf numFmtId="164" applyNumberFormat="1"/></cellXfs></styleSheet>""")
        sheets.forEachIndexed { i, s -> put("xl/worksheets/sheet${i + 1}.xml", sheetXml(s)) }
        z.finish()
    }
}
