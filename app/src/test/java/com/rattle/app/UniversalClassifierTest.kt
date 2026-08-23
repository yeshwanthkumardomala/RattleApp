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
}
