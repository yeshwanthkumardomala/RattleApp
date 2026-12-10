package com.dyk.rattle.core

/** Connection test for the user's Google Sheet web app: turns what Google sent back into the exact fix. */
object SheetCheck {
    /**
     * Explains what Google sent back when the connection test fails, with the exact fix. Null = connected.
     */
    fun diagnose(code: Int, body: String, landedUrl: String): String? {
        val b = body.lowercase()
        val title = Regex("<title>(.*?)</title>", RegexOption.IGNORE_CASE).find(body)?.groupValues?.get(1)?.trim().orEmpty()
        return when {
            body.contains("Rattle sheet connected") -> null
            body.contains("Unauthorized") -> "The script has a different Rattle ID. On this screen tap \"Send setup script to PC\", paste it into Apps Script again, Save, then Deploy › Manage deployments › Edit › New version › Deploy."
            landedUrl.contains("accounts.google.com") || b.contains("servicelogin") || (b.contains("sign in") && b.contains("google")) ->
                "Google asked to sign in, so the web app isn't public. In Apps Script: Deploy › Manage deployments › Edit (pencil) › Who has access: \"Anyone\" (not \"Anyone with Google account\") › Deploy."
            b.contains("authorization is required") || b.contains("authorisation is required") || b.contains("needs your permission") ->
                "The script hasn't been given permission yet. In Apps Script pick the function \"authorizeDrive\" at the top, click Run and allow access. Then Deploy › Manage deployments › Edit › Version: New version › Deploy."
            b.contains("script function not found") ->
                "The sheet has different code in it. Paste the whole Rattle script (Send setup script to PC), Save, then deploy a new version."
            code == 404 || b.contains("unable to open the file") || b.contains("page not found") ->
                "That deployment doesn't exist (any more). In Apps Script open Deploy › Manage deployments and copy the Web app URL shown there (it ends in /exec)."
            b.contains("referenceerror") || b.contains("typeerror") || b.contains("syntaxerror") || b.contains("exception:") ->
                "The script has an error: " + (title.ifBlank { body.take(120) }) + ". Paste the Rattle script again (the whole file), Save and deploy a new version."
            code !in 200..399 -> "Google returned HTTP $code. Check the URL and that access is set to \"Anyone\"."
            body.contains("\"status\"") -> "This is an older Rattle script. Paste the new one from this screen and deploy a new version."
            else -> "That URL isn't answering like a Rattle script" + (if (title.isNotBlank()) " (Google showed: \"$title\")" else "") +
                ". Check it ends in /exec, access is \"Anyone\", and the latest script is deployed as a new version."
        }
    }

}
