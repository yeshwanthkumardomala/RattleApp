package com.rattle.app

import com.rattle.app.util.MathEvaluator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MathEvaluatorTest {

    @Test
    fun testSimpleAddition() {
        val res = MathEvaluator.evaluate("120 + 45 + 15")
        assertEquals(180.0, res ?: 0.0, 0.001)
    }

    @Test
    fun testMixedOperations() {
        val res = MathEvaluator.evaluate("50 + 20 * 3")
        assertEquals(110.0, res ?: 0.0, 0.001)
    }

    @Test
    fun testDecimals() {
        val res = MathEvaluator.evaluate("12.50 + 7.50")
        assertEquals(20.0, res ?: 0.0, 0.001)
    }

    @Test
    fun testInvalidExpression() {
        val res = MathEvaluator.evaluate("hello + world")
        assertNull(res)
    }
}
