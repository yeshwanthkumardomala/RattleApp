package com.dyk.rattle.core

/** Shared ledger: who wrote a sheet row. Rows carry "Phone · Name" in the sheet's device column. */
object Together {
    fun tag(name: String): String = name.trim().let { if (it.isEmpty()) "Phone" else "Phone · $it" }
    fun person(device: String): String = device.substringAfter(" · ", "").trim()

    /**
     * True when a row belongs to someone else and must stay out of your own ledger.
     * Tagged rows: theirs unless the name is yours. Untagged rows (older phone rows, PC page, typed in the sheet)
     * belong to the sheet's owner.
     */
    fun isTheirs(device: String, me: String, iOwnTheSheet: Boolean): Boolean {
        if (me.isBlank()) return false // sharing off: everything is yours, as before
        val who = person(device)
        return if (who.isNotEmpty()) !who.equals(me.trim(), ignoreCase = true) else !iOwnTheSheet
    }
}
