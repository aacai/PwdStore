package zhiqiu.app.autofill

import android.app.PendingIntent
import android.app.assist.AssistStructure
import android.content.Intent
import android.os.CancellationSignal
import android.service.autofill.AutofillService
import android.service.autofill.Dataset
import android.service.autofill.FillCallback
import android.service.autofill.FillRequest
import android.service.autofill.FillResponse
import android.service.autofill.SaveCallback
import android.service.autofill.SaveInfo
import android.service.autofill.SaveRequest
import android.view.autofill.AutofillId
import android.view.autofill.AutofillValue
import android.widget.RemoteViews
import java.io.File
import zhiqiu.app.MainActivity
import zhiqiu.app.R
import zhiqiu.app.data.AppBootstrap
import zhiqiu.app.data.AppSession
import zhiqiu.app.data.PasswordRepository
import zhiqiu.app.passfill.PassfillCore

/**
 * 最小可用自动填充：保险库已解锁时，把条目作为可选 Dataset 提供；
 * 未解锁时弹出本应用解锁页（系统会再请求一次填充）。
 * 登录表单同时挂 SaveInfo，提交后由 [onSaveRequest] 拉起确认页回写新条目。
 */
class PwdAutofillService : AutofillService() {
    override fun onFillRequest(
        request: FillRequest,
        cancellationSignal: CancellationSignal,
        callback: FillCallback,
    ) {
        ensureBootstrap()
        val structure = request.fillContexts.lastOrNull()?.structure
        if (structure == null) {
            callback.onSuccess(null)
            return
        }
        val fields = parseFields(structure)
        if (fields.usernameId == null && fields.passwordId == null) {
            callback.onSuccess(null)
            return
        }
        val saveInfo = buildSaveInfo(fields)

        if (!AppSession.session.isUnlocked) {
            val authIntent = Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(EXTRA_AUTOFILL, true)
            }
            val sender = PendingIntent.getActivity(
                this,
                0,
                authIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            ).intentSender
            val presentation = RemoteViews(packageName, android.R.layout.simple_list_item_1).apply {
                setTextViewText(android.R.id.text1, getString(R.string.autofill_unlock))
            }
            val ids = listOfNotNull(fields.usernameId, fields.passwordId).toTypedArray()
            val response = FillResponse.Builder()
                .setAuthentication(ids, sender, presentation)
                .apply { if (saveInfo != null) setSaveInfo(saveInfo) }
                .build()
            callback.onSuccess(response)
            return
        }

        val entries = runCatching { PasswordRepository().getAllDecrypted() }.getOrDefault(emptyList())
        if (entries.isEmpty()) {
            // 即使库里还没有条目，也要挂 SaveInfo，首次登录后仍可保存
            callback.onSuccess(saveInfo?.let { FillResponse.Builder().setSaveInfo(it).build() })
            return
        }

        val origin = PassfillCore.Origin(
            packageHint = structure.activityComponent?.packageName.orEmpty(),
            webDomain = fields.webDomain,
        )
        val ranked = PassfillCore.rankEntries(entries, origin, titleOf = { it.title })

        val builder = FillResponse.Builder()
        ranked.forEach { entry ->
            val label = "${entry.title} · ${entry.username}"
            val presentation = RemoteViews(packageName, android.R.layout.simple_list_item_1).apply {
                setTextViewText(android.R.id.text1, label)
            }
            val dataset = Dataset.Builder(presentation)
            fields.usernameId?.let {
                dataset.setValue(it, AutofillValue.forText(entry.username), presentation)
            }
            fields.passwordId?.let {
                dataset.setValue(it, AutofillValue.forText(entry.password), presentation)
            }
            builder.addDataset(dataset.build())
        }
        if (saveInfo != null) builder.setSaveInfo(saveInfo)
        callback.onSuccess(builder.build())
    }

    override fun onSaveRequest(request: SaveRequest, callback: SaveCallback) {
        ensureBootstrap()
        val structure = request.fillContexts.lastOrNull()?.structure
        if (structure == null) {
            callback.onSuccess()
            return
        }
        val fields = parseFields(structure)
        val username = fields.usernameValue.orEmpty().trim()
        val password = fields.passwordValue.orEmpty()
        if (password.isEmpty() || username.isEmpty()) {
            callback.onSuccess()
            return
        }
        val appLabel = runCatching {
            val pm = packageManager
            val packageHint = structure.activityComponent?.packageName.orEmpty()
            if (packageHint.isBlank()) "" else pm.getApplicationLabel(pm.getApplicationInfo(packageHint, 0)).toString()
        }.getOrDefault("")
        val origin = PassfillCore.Origin(
            packageHint = structure.activityComponent?.packageName.orEmpty(),
            webDomain = fields.webDomain,
            appLabel = appLabel,
        )
        val (title, iconKey) = PassfillCore.suggestSave(origin)
        AutofillSavePayload.stash(
            AutofillSavePayload.Data(username, password, title, iconKey),
        )
        val intent = Intent(this, AutofillSaveActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        runCatching { startActivity(intent) }
        callback.onSuccess()
    }

    private fun buildSaveInfo(fields: Fields): SaveInfo? {
        val ids = listOfNotNull(fields.usernameId, fields.passwordId).toTypedArray()
        if (ids.isEmpty()) return null
        val type = if (fields.usernameId != null && fields.passwordId != null) {
            SaveInfo.SAVE_DATA_TYPE_USERNAME or SaveInfo.SAVE_DATA_TYPE_PASSWORD
        } else {
            SaveInfo.SAVE_DATA_TYPE_PASSWORD
        }
        return SaveInfo.Builder(type, ids)
            .setFlags(SaveInfo.FLAG_SAVE_ON_ALL_VIEWS_INVISIBLE)
            .build()
    }

    private fun ensureBootstrap() {
        if (AppBootstrap.isReady()) return
        val dir = File(filesDir, "PwdStore").also { it.mkdirs() }
        AppBootstrap.init(dir.absolutePath)
    }

    private data class Fields(
        val usernameId: AutofillId?,
        val passwordId: AutofillId?,
        val webDomain: String?,
        val usernameValue: String?,
        val passwordValue: String?,
    )

    private fun parseFields(structure: AssistStructure): Fields {
        var username: AutofillId? = null
        var password: AutofillId? = null
        var usernameValue: String? = null
        var passwordValue: String? = null
        var domain: String? = null
        fun walk(node: AssistStructure.ViewNode) {
            val hint = (node.autofillHints?.joinToString(",") ?: "").lowercase()
            val idEntry = node.idEntry?.lowercase().orEmpty()
            val html = node.htmlInfo
            val inputType = node.inputType
            val isPwd = hint.contains("password") ||
                idEntry.contains("password") ||
                idEntry.contains("passwd") ||
                (inputType and android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD) != 0 ||
                (inputType and android.text.InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD) != 0
            val isUser = hint.contains("username") ||
                hint.contains("email") ||
                idEntry.contains("user") ||
                idEntry.contains("email") ||
                idEntry.contains("account") ||
                idEntry.contains("login")
            val text = node.autofillValue?.textValue?.toString()
            if (isPwd && password == null) {
                password = node.autofillId
                passwordValue = text
            } else if (isUser && username == null) {
                username = node.autofillId
                usernameValue = text
            }
            html?.attributes?.forEach { pair ->
                if (pair.first.equals("type", true) && pair.second.equals("password", true)) {
                    if (password == null) {
                        password = node.autofillId
                        passwordValue = text
                    }
                }
            }
            if (domain == null) {
                val web = node.webDomain
                if (!web.isNullOrBlank()) domain = web
            }
            for (i in 0 until node.childCount) walk(node.getChildAt(i))
        }
        for (i in 0 until structure.windowNodeCount) {
            walk(structure.getWindowNodeAt(i).rootViewNode)
        }
        return Fields(username, password, domain, usernameValue, passwordValue)
    }

    companion object {
        const val EXTRA_AUTOFILL = "pwdstore_autofill"
    }
}
