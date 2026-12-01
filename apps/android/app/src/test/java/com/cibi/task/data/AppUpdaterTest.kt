package com.cibi.task.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdaterTest {
    @Test
    fun comparesVersionsNumberByNumber() {
        assertTrue(isNewerVersion("0.12.0", "0.11.0"))
        assertTrue(isNewerVersion("v0.10.0", "0.9.9"))
        assertTrue(isNewerVersion("1.0", "0.99.9"))
        assertFalse(isNewerVersion("0.11.0", "0.11.0"))
        assertFalse(isNewerVersion("0.10.2", "0.11.0"))
    }

    @Test
    fun readsTheApkFromAGitHubRelease() {
        val release =
            parseRelease(
                """
                {"tag_name":"v0.12.0","body":"Edit steps\n","assets":[
                  {"name":"notes.txt","browser_download_url":"https://example.com/notes.txt"},
                  {"name":"crou-0.12.0.apk","browser_download_url":"https://example.com/crou.apk"}
                ]}
                """.trimIndent(),
            )
        assertEquals(AppRelease("0.12.0", "https://example.com/crou.apk", "Edit steps"), release)
    }

    @Test
    fun ignoresAReleaseWithoutAnApk() {
        assertNull(parseRelease("""{"tag_name":"v0.5.5","body":null,"assets":[]}"""))
    }
}
