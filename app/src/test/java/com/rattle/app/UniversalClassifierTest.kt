package com.rattle.app

import com.rattle.app.data.model.ExpenseCategory
import com.rattle.app.util.IntentType
import com.rattle.app.util.UniversalClassifier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UniversalClassifierTest {

    @Test
    fun testAccomplishmentClassification() {
        val result = UniversalClassifier.classify("Finished motor calibration")
        assertEquals(IntentType.ACCOMPLISHMENT, result.type)
        assertEquals("Finished motor calibration", result.cleanContent)
    }

    @Test
    fun testTaskClassification() {
        val task1 = UniversalClassifier.classify("Need to test the camera")
        assertEquals(IntentType.TASK, task1.type)

        val task2 = UniversalClassifier.classify("Remember to buy filament")
        assertEquals(IntentType.TASK, task2.type)

        val task3 = UniversalClassifier.classify("Call Rahul tomorrow")
        assertEquals(IntentType.TASK, task3.type)
    }

    @Test
    fun testIdeaClassification() {
        val result = UniversalClassifier.classify("New idea: automatic pen changing")
        assertEquals(IntentType.IDEA, result.type)
        assertEquals("automatic pen changing", result.cleanContent)
    }

    @Test
    fun testExpenseClassification() {
        val exp1 = UniversalClassifier.classify("Spent 250 on lunch")
        assertEquals(IntentType.EXPENSE, exp1.type)
        assertEquals(250.0, exp1.expenseAmount)
        assertEquals(ExpenseCategory.FOOD, exp1.expenseCategory)

        val exp2 = UniversalClassifier.classify("Bought new motor for 450")
        assertEquals(IntentType.EXPENSE, exp2.type)
        assertEquals(450.0, exp2.expenseAmount)

        val exp3 = UniversalClassifier.classify("Bought 3 books for 450")
        assertEquals(IntentType.EXPENSE, exp3.type)
        assertEquals(450.0, exp3.expenseAmount)

        val exp4 = UniversalClassifier.classify("Paid 120 for coffee")
        assertEquals(IntentType.EXPENSE, exp4.type)
        assertEquals(120.0, exp4.expenseAmount)
        assertEquals(ExpenseCategory.FOOD, exp4.expenseCategory)
    }

    @Test
    fun testStartSessionClassification() {
        val result = UniversalClassifier.classify("I'm working on the XT Plotter today")
        assertEquals(IntentType.START_SESSION, result.type)
        assertEquals("XT Plotter", result.targetProjectName)
    }

    @Test
    fun testJournalClassification() {
        val result = UniversalClassifier.classify("Today I finished my robot project")
        assertEquals(IntentType.JOURNAL, result.type)
    }

    @Test
    fun testMilestoneClassification() {
        val result = UniversalClassifier.classify("Milestone: first successful drawing")
        assertEquals(IntentType.MILESTONE, result.type)
        assertEquals("first successful drawing", result.cleanContent)
    }

    @Test
    fun testCompoundMultiActionClassification() {
        val compoundInput = "Spent 150 on lunch and 450 on groceries"
        val results = UniversalClassifier.classifyMulti(compoundInput)
        assertEquals(2, results.size)
        assertEquals(IntentType.EXPENSE, results[0].type)
        assertEquals(150.0, results[0].expenseAmount)
        assertEquals(IntentType.EXPENSE, results[1].type)
        assertEquals(450.0, results[1].expenseAmount)

        val mixedInput = "Finished motor calibration and remember to buy screws tomorrow"
        val mixedResults = UniversalClassifier.classifyMulti(mixedInput)
        assertEquals(2, mixedResults.size)
        assertEquals(IntentType.ACCOMPLISHMENT, mixedResults[0].type)
        assertEquals(IntentType.TASK, mixedResults[1].type)
    }
}
