package com.rattle.app.util

import com.rattle.app.data.model.ExpenseCategory
import java.util.Locale

enum class IntentType {
    ACCOMPLISHMENT,
    TASK,
    IDEA,
    MILESTONE,
    EXPENSE,
    JOURNAL,
    START_SESSION,
    NOTE
}

data class ClassifiedIntent(
    val type: IntentType,
    val cleanContent: String,
    val targetProjectName: String? = null,
    val expenseAmount: Double? = null,
    val expenseCategory: ExpenseCategory = ExpenseCategory.OTHER,
    val expenseWalletName: String? = null
)

object UniversalClassifier {

    private val accomplishmentKeywords = listOf(
        "finished", "completed", "done with", "fixed", "assembled",
        "integrated", "tested", "built", "calibrated", "shipped",
        "implemented", "debugged", "resolved", "solved", "created",
        "configured", "deployed", "wrote", "documented"
    )

    private val taskKeywords = listOf(
        "need to", "remember to", "todo", "to do", "must", "have to",
        "remind me to", "check", "call", "buy", "order", "purchase",
        "clean", "send", "review", "follow up"
    )

    private val ideaKeywords = listOf(
        "new idea:", "new idea", "idea:", "idea", "what if",
        "could we", "thought:", "brainstorm", "concept"
    )

    private val milestoneKeywords = listOf(
        "milestone:", "milestone", "phase 1", "phase 2", "v1.0",
        "first successful", "project started", "kickoff", "launch"
    )

    private val sessionTriggers = listOf(
        Regex("i'm working on (?:the )?([a-zA-Z0-9 _-]+?)(?: today)?$", RegexOption.IGNORE_CASE),
        Regex("working on (?:the )?([a-zA-Z0-9 _-]+?)(?: today)?$", RegexOption.IGNORE_CASE),
        Regex("start (?:the )?([a-zA-Z0-9 _-]+?)(?: session)?$", RegexOption.IGNORE_CASE)
    )

    fun classify(rawText: String, knownProjects: List<String> = emptyList()): ClassifiedIntent {
        val trimmed = rawText.trim()
        if (trimmed.isEmpty()) {
            return ClassifiedIntent(IntentType.NOTE, "")
        }

        val lower = trimmed.lowercase(Locale.ROOT)

        // 1. Check for Project Session Trigger: "I'm working on the XT Plotter today"
        for (regex in sessionTriggers) {
            val match = regex.find(trimmed)
            if (match != null) {
                val proj = match.groupValues[1].trim()
                if (proj.isNotEmpty()) {
                    return ClassifiedIntent(
                        type = IntentType.START_SESSION,
                        cleanContent = "Started session on $proj",
                        targetProjectName = proj
                    )
                }
            }
        }

        // 2. Check for Expense Intent: "Spent 250 on lunch", "Bought motor for 450", "Coffee 120"
        val hasMoneyTrigger = lower.contains("spent") || lower.contains("paid") ||
                lower.contains("bought") || lower.contains("earned") ||
                lower.contains("₹") || lower.contains("$") || lower.contains("rs")

        val digitMatch = Regex("(\\d+(?:\\.\\d{1,2})?)").find(lower)
        if (hasMoneyTrigger && digitMatch != null) {
            val amount = digitMatch.groupValues[1].toDoubleOrNull()
            if (amount != null && amount > 0) {
                val parsedExpense = VoiceExpenseParser.parse(trimmed, emptyList())
                return ClassifiedIntent(
                    type = IntentType.EXPENSE,
                    cleanContent = trimmed,
                    expenseAmount = amount,
                    expenseCategory = parsedExpense.category,
                    expenseWalletName = null
                )
            }
        }

        // 3. Check for Micro-Journal
        if (lower.startsWith("today i ") || lower.startsWith("journal:") || lower.startsWith("journal ") || lower.contains("feeling ") || lower.contains("reflected on")) {
            val clean = trimmed.replace(Regex("(?i)^journal:?\\s*"), "")
            return ClassifiedIntent(
                type = IntentType.JOURNAL,
                cleanContent = clean,
                targetProjectName = findMentionedProject(lower, knownProjects)
            )
        }

        // 4. Check for Milestone
        for (kw in milestoneKeywords) {
            if (lower.startsWith(kw) || lower.contains("\\b$kw\\b".toRegex())) {
                val clean = trimmed.replace(Regex("(?i)^milestone:?\\s*"), "")
                return ClassifiedIntent(
                    type = IntentType.MILESTONE,
                    cleanContent = clean,
                    targetProjectName = findMentionedProject(lower, knownProjects)
                )
            }
        }

        // 5. Check for Idea
        for (kw in ideaKeywords) {
            if (lower.startsWith(kw) || lower.contains("\\b$kw\\b".toRegex())) {
                val clean = trimmed.replace(Regex("(?i)^(?:new )?idea:?\\s*"), "")
                return ClassifiedIntent(
                    type = IntentType.IDEA,
                    cleanContent = clean,
                    targetProjectName = findMentionedProject(lower, knownProjects)
                )
            }
        }

        // 6. Check for Accomplishment (Reverse To-Do)
        for (kw in accomplishmentKeywords) {
            if (lower.startsWith(kw) || lower.contains("\\b$kw\\b".toRegex())) {
                val clean = trimmed.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.ROOT) else it.toString() }
                return ClassifiedIntent(
                    type = IntentType.ACCOMPLISHMENT,
                    cleanContent = clean,
                    targetProjectName = findMentionedProject(lower, knownProjects)
                )
            }
        }

        // 7. Check for Task / Open Loop / Reminder
        for (kw in taskKeywords) {
            if (lower.startsWith(kw) || lower.contains("\\b$kw\\b".toRegex())) {
                val clean = trimmed.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.ROOT) else it.toString() }
                return ClassifiedIntent(
                    type = IntentType.TASK,
                    cleanContent = clean,
                    targetProjectName = findMentionedProject(lower, knownProjects)
                )
            }
        }

        // 8. Low-confidence fallback: generic Note
        return ClassifiedIntent(
            type = IntentType.NOTE,
            cleanContent = trimmed,
            targetProjectName = findMentionedProject(lower, knownProjects)
        )
    }

    private fun findMentionedProject(lowerText: String, knownProjects: List<String>): String? {
        for (proj in knownProjects) {
            if (lowerText.contains(proj.lowercase(Locale.ROOT))) {
                return proj
            }
        }
        return null
    }
}
