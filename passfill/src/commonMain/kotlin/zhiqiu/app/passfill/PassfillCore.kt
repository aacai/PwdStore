package zhiqiu.app.passfill

import zhiqiu.app.data.IconCatalog
import zhiqiu.app.data.PasswordCategory
import zhiqiu.app.data.PasswordEntry
import zhiqiu.app.data.PlatformTime

/**
 * 自动填充的跨平台核心逻辑：表单匹配、标题/图标推断、去重与条目组装。
 *
 * 各平台只负责「采集表单字段 + 调用系统填充/保存 UI」，把与 UI 无关的
 * 判断收敛在这里，供 Android / 桌面 / 鸿蒙等宿主复用。
 */
object PassfillCore {
    /** 登录来源提示，由平台层采集后传入。 */
    data class Origin(
        val packageHint: String = "",
        val webDomain: String? = null,
        val appLabel: String = "",
    )

    /** 按来源相关度对条目排序，越可能匹配的越靠前。 */
    fun <T> rankEntries(
        entries: List<T>,
        origin: Origin,
        limit: Int = 10,
        titleOf: (T) -> String,
    ): List<T> {
        val packageHint = origin.packageHint.lowercase()
        val hostHint = origin.webDomain?.lowercase()?.removePrefix("www.").orEmpty()
        return entries.sortedByDescending { entry ->
            val title = titleOf(entry).lowercase()
            when {
                hostHint.isNotEmpty() && title.contains(hostHint.substringBefore('.')) -> 3
                packageHint.isNotEmpty() && packageHint.contains(title.filter { it.isLetterOrDigit() }) -> 2
                title.any { it.isLetter() } && packageHint.contains(title.take(4).lowercase()) -> 1
                else -> 0
            }
        }.take(limit)
    }

    /** 根据登录来源推断默认条目名称与图标 key。 */
    fun suggestSave(origin: Origin): Pair<String, String> {
        val domain = origin.webDomain?.lowercase()?.removePrefix("www.")
        if (!domain.isNullOrBlank()) {
            val core = domain.substringBefore('.')
            val icon = IconCatalog.all.find { it.key.equals(core, true) }?.key ?: "other"
            return core.replaceFirstChar { it.uppercase() } to icon
        }
        val lower = origin.packageHint.lowercase()
        when {
            lower.contains("tencent.mm") -> return "微信" to "weixin"
            lower.contains("mobileqq") -> return "QQ" to "qq"
        }
        val label = origin.appLabel
        val icon = IconCatalog.all.find { it.name.equals(label, ignoreCase = true) }?.key ?: "other"
        return (label.ifBlank { origin.packageHint.substringAfterLast('.') }) to icon
    }

    /** 标题 + 账号 + 密码全等视为已存在，避免重复保存。 */
    fun isDuplicate(
        entries: List<PasswordEntry>,
        title: String,
        username: String,
        password: String,
    ): Boolean = entries.any { it.title == title && it.username == username && it.password == password }

    /** 组装待入库条目（含时间戳）。 */
    fun buildEntry(
        title: String,
        username: String,
        password: String,
        category: PasswordCategory = PasswordCategory.OTHER,
        iconKey: String = "other",
    ): PasswordEntry = PasswordEntry(
        id = "",
        title = title,
        username = username,
        password = password,
        category = category.name,
        createdAt = PlatformTime.nowMillis(),
        iconKey = iconKey,
    )
}
