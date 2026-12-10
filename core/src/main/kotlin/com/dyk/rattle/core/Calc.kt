package com.dyk.rattle.core

import kotlin.math.roundToLong

/**
 * Amount field calculator: "50+20", "120-15.5", "2*35+10", "1,250", "₹ 99".
 * Returns paise, or null when the text isn't a valid positive amount.
 */
object Calc {
    fun paise(input: String?): Long? {
        val v = eval(input) ?: return null
        if (v <= 0.0 || v.isNaN() || v.isInfinite() || v > 1e11) return null
        return (v * 100).roundToLong()
    }

    /** True when the text contains an operator, so the UI can show "= ₹70" under the field. */
    fun isExpression(input: String?): Boolean {
        val s = clean(input ?: return false)
        return s.drop(1).any { it in "+-*/" }
    }

    fun eval(input: String?): Double? {
        val s = clean(input ?: return null)
        if (s.isEmpty()) return null
        val tokens = ArrayList<String>()
        val num = StringBuilder()
        for ((i, ch) in s.withIndex()) {
            if (ch in "+-*/") {
                if (num.isEmpty() && ch == '-' && (i == 0)) { num.append(ch); continue }
                if (num.isEmpty()) return null
                tokens.add(num.toString()); tokens.add(ch.toString()); num.clear()
            } else if (ch.isDigit() || ch == '.') num.append(ch) else return null
        }
        if (num.isEmpty()) {
            // trailing operator while typing: "50+" -> evaluate what we have
            if (tokens.isEmpty()) return null
            tokens.removeAt(tokens.size - 1)
        } else tokens.add(num.toString())
        var total = 0.0
        var term = tokens[0].toDoubleOrNull() ?: return null
        var op = '+'
        var i = 1
        while (i + 1 < tokens.size) {
            val o = tokens[i][0]
            val v = tokens[i + 1].toDoubleOrNull() ?: return null
            when (o) {
                '*' -> term *= v
                '/' -> { if (v == 0.0) return null; term /= v }
                else -> { total = if (op == '+') total + term else total - term; op = o; term = v }
            }
            i += 2
        }
        total = if (op == '+') total + term else total - term
        return Math.round(total * 100) / 100.0
    }

    /**
     * Full calculator: + - × ÷, brackets, decimals and percent. Percent works like a shop calculator:
     * "500+18%" = 590 (adds 18% of 500), "500-10%" = 450, "200×18%" = 36, "50%" = 0.5.
     * Returns null for an incomplete or invalid expression (or division by zero). Unclosed brackets are closed.
     */
    fun evaluate(input: String?): Double? {
        val s = clean(input ?: return null)
        if (s.isEmpty()) return null
        val opens = s.count { it == '(' } - s.count { it == ')' }
        if (opens < 0) return null
        val p = Parser(s + ")".repeat(opens))
        return try {
            val v = p.expr().v
            if (p.i != p.s.length || v.isNaN() || v.isInfinite()) null else v
        } catch (_: Exception) { null }
    }

    private class V(val v: Double, val pct: Boolean = false)
    private class Parser(val s: String) {
        var i = 0
        fun expr(): V {
            var left = term().let { if (it.pct) V(it.v) else it }
            while (i < s.length && (s[i] == '+' || s[i] == '-')) {
                val op = s[i++]; val r = term()
                val rv = if (r.pct) left.v * r.v else r.v // "a + b%" = a + a×b/100
                left = V(if (op == '+') left.v + rv else left.v - rv)
            }
            return left
        }
        fun term(): V {
            var left = factor()
            while (i < s.length && (s[i] == '*' || s[i] == '/')) {
                val op = s[i++]; val r = factor()
                left = if (op == '*') V(left.v * r.v) else { require(r.v != 0.0); V(left.v / r.v) }
            }
            return left
        }
        fun factor(): V {
            require(i < s.length)
            if (s[i] == '-') { i++; val f = factor(); return V(-f.v, f.pct) }
            if (s[i] == '+') { i++; return factor() }
            val base = if (s[i] == '(') { i++; val e = expr(); require(i < s.length && s[i] == ')'); i++; e.v }
            else {
                val st = i
                while (i < s.length && (s[i].isDigit() || s[i] == '.')) i++
                require(i > st); s.substring(st, i).toDouble()
            }
            if (i < s.length && s[i] == '%') { i++; return V(base / 100.0, true) }
            return V(base)
        }
    }

    private fun clean(s: String) = s.replace(",", "").replace("₹", "").replace(" ", "")
        .replace("×", "*").replace("x", "*").replace("X", "*").replace("÷", "/").replace("−", "-").trim()
}
