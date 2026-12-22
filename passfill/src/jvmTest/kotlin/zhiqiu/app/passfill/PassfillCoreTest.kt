package zhiqiu.app.passfill

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import zhiqiu.app.data.PasswordEntry

class PassfillCoreTest {
    private fun entry(title: String, username: String = "u", password: String = "p") = PasswordEntry(
        id = title,
        title = title,
        username = username,
        password = password,
        createdAt = 0L,
    )

    @Test
    fun rank_by_domain_then_package() {
        val entries = listOf(entry("QQ"), entry("github"), entry("other"))
        val ranked = PassfillCore.rankEntries(
            entries,
            PassfillCore.Origin(webDomain = "www.github.com"),
            titleOf = { it.title },
        )
        assertEquals("github", ranked.first().title)
    }

    @Test
    fun suggest_title_from_domain() {
        val (title, icon) = PassfillCore.suggestSave(PassfillCore.Origin(webDomain = "github.com"))
        assertEquals("Github", title)
        assertEquals("github", icon)
    }

    @Test
    fun suggest_title_from_known_package() {
        val (title, icon) = PassfillCore.suggestSave(PassfillCore.Origin(packageHint = "com.tencent.mm"))
        assertEquals("微信", title)
        assertEquals("weixin", icon)
    }

    @Test
    fun duplicate_detected_by_title_username_password() {
        val e = entry("QQ", "me", "secret")
        assertTrue(PassfillCore.isDuplicate(listOf(e), "QQ", "me", "secret"))
        assertTrue(!PassfillCore.isDuplicate(listOf(e), "QQ", "me", "other"))
    }
}
