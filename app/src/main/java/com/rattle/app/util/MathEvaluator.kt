package com.rattle.app.util

object MathEvaluator {

    fun evaluate(expression: String): Double? {
        val clean = expression.replace(" ", "").trim()
        if (clean.isEmpty()) return null

        // Direct number
        clean.toDoubleOrNull()?.let { return it }

        // Must contain valid arithmetic characters only
        if (!clean.matches(Regex("^[0-9+*/.-]+$"))) return null

        return try {
            val tokens = tokenize(clean)
            if (tokens.isEmpty()) return null
            evaluateTokens(tokens)
        } catch (_: Exception) {
            null
        }
    }

    private fun tokenize(expr: String): List<String> {
        val tokens = mutableListOf<String>()
        var currentNumber = StringBuilder()

        for (i in expr.indices) {
            val char = expr[i]
            if (char.isDigit() || char == '.') {
                currentNumber.append(char)
            } else if (char in listOf('+', '-', '*', '/')) {
                if (currentNumber.isNotEmpty()) {
                    tokens.add(currentNumber.toString())
                    currentNumber = StringBuilder()
                } else if (char == '-' && (tokens.isEmpty() || tokens.last() in listOf("+", "-", "*", "/"))) {
                    // Negative number prefix
                    currentNumber.append(char)
                    continue
                }
                tokens.add(char.toString())
            }
        }
        if (currentNumber.isNotEmpty()) {
            tokens.add(currentNumber.toString())
        }
        return tokens
    }

    private fun evaluateTokens(tokens: List<String>): Double {
        // Pass 1: Multiplication and Division
        val pass1 = mutableListOf<String>()
        var i = 0
        while (i < tokens.size) {
            val token = tokens[i]
            if (token == "*" || token == "/") {
                val prev = pass1.removeAt(pass1.lastIndex).toDouble()
                val next = tokens[i + 1].toDouble()
                val res = if (token == "*") prev * next else if (next != 0.0) prev / next else 0.0
                pass1.add(res.toString())
                i += 2
            } else {
                pass1.add(token)
                i++
            }
        }

        // Pass 2: Addition and Subtraction
        var result = pass1[0].toDouble()
        var j = 1
        while (j < pass1.size) {
            val op = pass1[j]
            val nextVal = pass1[j + 1].toDouble()
            if (op == "+") {
                result += nextVal
            } else if (op == "-") {
                result -= nextVal
            }
            j += 2
        }

        return result
    }
}
