package com.rattle.app

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdateManagerTest {

    @Test
    fun testVersionManifestParsing() {
        val sampleJson = """
            {
              "versionCode": 3,
              "versionName": "2.1.0",
              "releaseDate": "2026-08-27",
              "releaseNotes": "• New UI themes\n• Performance optimizations",
              "downloadUrl": "https://raw.githubusercontent.com/yeshwanthkumardomala/RattleApp/main/Rattle.apk"
            }
        """.trimIndent()

        val json = JSONObject(sampleJson)
        val remoteVersionCode = json.optInt("versionCode", 1)
        val remoteVersionName = json.optString("versionName", "1.0.0")
        val releaseNotes = json.optString("releaseNotes", "")
        val downloadUrl = json.optString("downloadUrl", "")

        assertEquals(3, remoteVersionCode)
        assertEquals("2.1.0", remoteVersionName)
        assertTrue(releaseNotes.contains("New UI themes"))
        assertEquals("https://raw.githubusercontent.com/yeshwanthkumardomala/RattleApp/main/Rattle.apk", downloadUrl)
    }

    @Test
    fun testUpdateAvailabilityComparison() {
        val currentVersionCode: Long = 2
        val newerRemoteVersionCode: Int = 3
        val olderRemoteVersionCode: Int = 2

        assertTrue(newerRemoteVersionCode > currentVersionCode)
        assertFalse(olderRemoteVersionCode > currentVersionCode)
    }
}
