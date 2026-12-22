package zhiqiu.app.autofill

import android.app.Activity
import android.os.Bundle
import android.text.InputType
import android.view.View
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.Spinner
import android.widget.Toast
import java.io.File
import zhiqiu.app.R
import zhiqiu.app.data.AppBootstrap
import zhiqiu.app.data.AppSession
import zhiqiu.app.data.PasswordCategory
import zhiqiu.app.data.PasswordRepository
import zhiqiu.app.i18n.I18n
import zhiqiu.app.passfill.PassfillCore

/**
 * 自动填充「保存密码」确认页。
 * 从 [AutofillSavePayload] 一次性取出待保存凭据（不经 Intent 传明文），
 * 未解锁时先输入主密码解锁，解锁后允许修改名称/账号/密码/分类再入库。
 */
class AutofillSaveActivity : Activity() {
    private val repository by lazy { PasswordRepository() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val payload = AutofillSavePayload.take() ?: run { finish(); return }
        val dir = File(filesDir, "PwdStore").also { it.mkdirs() }
        AppBootstrap.init(dir.absolutePath)

        setContentView(R.layout.activity_autofill_save)
        val unlockContainer = findViewById<View>(R.id.unlockContainer)
        val saveContainer = findViewById<View>(R.id.saveContainer)
        val masterInput = findViewById<EditText>(R.id.masterInput)
        val unlockButton = findViewById<Button>(R.id.unlockButton)
        val titleInput = findViewById<EditText>(R.id.titleInput)
        val usernameInput = findViewById<EditText>(R.id.usernameInput)
        val passwordInput = findViewById<EditText>(R.id.passwordInput)
        val showPassword = findViewById<CheckBox>(R.id.showPassword)
        val categorySpinner = findViewById<Spinner>(R.id.categorySpinner)
        val confirmButton = findViewById<Button>(R.id.confirmButton)
        val cancelButton = findViewById<Button>(R.id.cancelButton)

        val categories = PasswordCategory.entries
        categorySpinner.adapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_dropdown_item,
            categories.map { I18n.strings.categoryLabel(it) },
        )
        titleInput.setText(payload.suggestedTitle)
        usernameInput.setText(payload.username)
        passwordInput.setText(payload.password)
        showPassword.setOnCheckedChangeListener { _, checked ->
            val selection = passwordInput.selectionStart
            passwordInput.inputType = if (checked) {
                InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
            } else {
                InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            }
            passwordInput.setSelection(selection)
        }

        fun showForm() {
            unlockContainer.visibility = View.GONE
            saveContainer.visibility = View.VISIBLE
        }

        fun unlockAndShow() {
            val ok = runCatching { repository.verifyMasterPassword(masterInput.text.toString()) }
                .getOrDefault(false)
            if (ok) {
                masterInput.setText("")
                showForm()
            } else {
                Toast.makeText(this, R.string.autofill_save_wrong_master, Toast.LENGTH_SHORT).show()
            }
        }

        unlockButton.setOnClickListener { unlockAndShow() }
        masterInput.setOnEditorActionListener { _, _, _ -> unlockAndShow(); true }

        confirmButton.setOnClickListener {
            if (!AppSession.session.isUnlocked) {
                unlockContainer.visibility = View.VISIBLE
                return@setOnClickListener
            }
            val title = titleInput.text.toString().trim()
            val username = usernameInput.text.toString().trim()
            val password = passwordInput.text.toString()
            if (title.isEmpty() || username.isEmpty() || password.isEmpty()) {
                Toast.makeText(this, R.string.autofill_save_hint, Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            val existing = runCatching { repository.getAllDecrypted() }.getOrDefault(emptyList())
            val duplicate = PassfillCore.isDuplicate(existing, title, username, password)
            if (!duplicate) {
                val category = categories.getOrNull(categorySpinner.selectedItemPosition)
                    ?: PasswordCategory.OTHER
                runCatching {
                    repository.add(
                        PassfillCore.buildEntry(
                            title = title,
                            username = username,
                            password = password,
                            category = category,
                            iconKey = payload.iconKey,
                        ),
                    )
                }
            }
            Toast.makeText(
                this,
                if (duplicate) R.string.autofill_save_duplicate else R.string.autofill_save_done,
                Toast.LENGTH_SHORT,
            ).show()
            finish()
        }
        cancelButton.setOnClickListener { finish() }

        if (AppSession.session.isUnlocked) showForm() else unlockContainer.visibility = View.VISIBLE
    }

}

/** 一次性内存载荷：避免在 Intent / 系统日志中留下明文密码。 */
object AutofillSavePayload {
    data class Data(
        val username: String,
        val password: String,
        val suggestedTitle: String,
        val iconKey: String,
    )

    @Volatile
    private var pending: Data? = null

    fun stash(data: Data) {
        pending = data
    }

    fun take(): Data? {
        val data = pending
        pending = null
        return data
    }
}
