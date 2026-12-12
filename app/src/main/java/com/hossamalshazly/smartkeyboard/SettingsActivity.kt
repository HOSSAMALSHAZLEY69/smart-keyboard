package com.hossamalshazly.smartkeyboard

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.text.InputType
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import org.json.JSONArray
import org.json.JSONObject

/** Settings, backup and the privacy note. */
class SettingsActivity : Activity() {

    private lateinit var prefs: Prefs
    private lateinit var keyField: EditText
    private lateinit var modelLabel: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = Prefs(this)

        val scroll = ScrollView(this)
        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.setPadding(dp(20), dp(24), dp(20), dp(32))
        root.setBackgroundColor(Color.WHITE)
        scroll.addView(root)

        root.addView(heading("المساعد (Gemini)"))
        root.addView(note("المفتاح من Google AI Studio، بيتخزن على الجهاز بس ومش بيتبعت لأي مكان غير Google."))
        keyField = EditText(this)
        keyField.hint = "Gemini API key"
        keyField.setText(prefs.geminiKey)
        keyField.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
        root.addView(keyField)
        root.addView(row(
            button("احفظ المفتاح") {
                prefs.geminiKey = keyField.text.toString().trim()
                prefs.model = ""
                prefs.modelCache = ""
                toast("اتحفظ")
            },
            button("هات الموديلات المتاحة") { refreshModels() }
        ))
        modelLabel = note("الموديل الحالي: " + prefs.model.ifBlank { "تلقائي (أول موديل متاح)" })
        root.addView(modelLabel)
        root.addView(button("اختار موديل") { pickModel() })

        root.addView(heading("الكيبورد"))
        root.addView(switchRow("اهتزاز عند الضغط", prefs.haptics) { prefs.haptics = it })
        root.addView(switchRow("صوت عند الضغط", prefs.soundOnKey) { prefs.soundOnKey = it })
        root.addView(switchRow("صف أرقام فوق الحروف", prefs.showNumberRow) { prefs.showNumberRow = it })

        root.addView(heading("الحافظة"))
        root.addView(switchRow("تسجيل اللي بتنسخه", prefs.clipboardEnabled) { prefs.clipboardEnabled = it })
        root.addView(note("بيتمسح بعد كام ساعة (المثبّت بيفضل):"))
        val hours = EditText(this)
        hours.inputType = InputType.TYPE_CLASS_NUMBER
        hours.setText(prefs.clipboardRetentionHours.toString())
        root.addView(hours)
        root.addView(button("احفظ المدة") {
            val value = hours.text.toString().toIntOrNull() ?: 24
            prefs.clipboardRetentionHours = value.coerceIn(1, 720)
            toast("اتحفظ: ${prefs.clipboardRetentionHours} ساعة")
        })
        root.addView(button("امسح الحافظة كلها") {
            ClipStore.clear(this)
            toast("اتمسحت")
        })

        root.addView(heading("نسخة احتياطية"))
        root.addView(note("النسخة فيها الإعدادات والسنِبتس والحافظة، ومش فيها مفتاح Gemini."))
        root.addView(row(
            button("تصدير") { exportBackup() },
            button("استيراد") { importBackup() }
        ))

        root.addView(heading("الخصوصية"))
        root.addView(
            note(
                "الكيبورد بيشتغل من غير نت. النت بيتستخدم بس لما تطلب من المساعد حاجة. " +
                    "الحافظة والسنِبتس متشفّرين بمفتاح في Android Keystore. " +
                    "مفيش تحليلات ولا تتبّع، ومفيش أي بيانات بتروح لمطوّر التطبيق."
            )
        )
        root.addView(heading("عن التطبيق"))
        root.addView(note("Smart Keyboard — نسخة 1.2.0\nحزمة: $packageName"))

        setContentView(scroll)
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun heading(text: String): TextView {
        val view = TextView(this)
        view.text = text
        view.textSize = 18f
        view.setPadding(0, dp(20), 0, dp(6))
        return view
    }

    private fun note(text: String): TextView {
        val view = TextView(this)
        view.text = text
        view.textSize = 13f
        view.setPadding(0, dp(4), 0, dp(8))
        return view
    }

    private fun button(text: String, onClick: () -> Unit): Button {
        val view = Button(this)
        view.text = text
        view.isAllCaps = false
        view.setOnClickListener { onClick() }
        return view
    }

    private fun row(vararg views: Button): LinearLayout {
        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL
        for (view in views) {
            row.addView(view, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        }
        return row
    }

    private fun switchRow(text: String, checked: Boolean, onChange: (Boolean) -> Unit): Switch {
        val view = Switch(this)
        view.text = text
        view.textSize = 15f
        view.isChecked = checked
        view.setPadding(0, dp(8), 0, dp(8))
        view.setOnCheckedChangeListener { _, value -> onChange(value) }
        return view
    }

    private fun toast(text: String) {
        Toast.makeText(this, text, Toast.LENGTH_SHORT).show()
    }

    private fun refreshModels() {
        prefs.geminiKey = keyField.text.toString().trim()
        if (prefs.geminiKey.isBlank()) {
            toast("حط المفتاح الأول")
            return
        }
        toast("بنجيب الموديلات…")
        Thread {
            val message = try {
                val models = GeminiClient.listModels(prefs.geminiKey)
                prefs.modelCache = models.joinToString("\n")
                "لقيت ${models.size} موديل"
            } catch (e: Exception) {
                "خطأ: " + (e.message ?: "")
            }
            runOnUiThread {
                toast(message)
                modelLabel.text = "الموديل الحالي: " + prefs.model.ifBlank { "تلقائي (أول موديل متاح)" }
            }
        }.start()
    }

    private fun pickModel() {
        val models = prefs.modelCache.lines().filter { it.isNotBlank() }
        if (models.isEmpty()) {
            toast("اضغط «هات الموديلات المتاحة» الأول")
            return
        }
        val options = ArrayList<String>()
        options.add("تلقائي (أول موديل متاح)")
        options.addAll(models)
        AlertDialog.Builder(this)
            .setTitle("اختار موديل")
            .setItems(options.toTypedArray()) { _, index ->
                prefs.model = if (index == 0) "" else options[index]
                modelLabel.text = "الموديل الحالي: " + prefs.model.ifBlank { "تلقائي (أول موديل متاح)" }
            }
            .show()
    }

    private fun exportBackup() {
        val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "application/json"
            putExtra(Intent.EXTRA_TITLE, "smart-keyboard-backup.json")
        }
        startActivityForResult(intent, REQ_EXPORT)
    }

    private fun importBackup() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "application/json"
        }
        startActivityForResult(intent, REQ_IMPORT)
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != RESULT_OK || data?.data == null) return
        val uri = data.data!!
        try {
            if (requestCode == REQ_EXPORT) {
                val json = buildBackup().toString(2)
                contentResolver.openOutputStream(uri)?.use { it.write(json.toByteArray(Charsets.UTF_8)) }
                prefs.lastBackupAt = System.currentTimeMillis()
                toast("اتصدّرت")
            } else if (requestCode == REQ_IMPORT) {
                val text = contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
                applyBackup(JSONObject(text))
                toast("اتستوردت")
            }
        } catch (e: Exception) {
            toast("فشل: " + (e.message ?: ""))
        }
    }

    private fun buildBackup(): JSONObject {
        val root = JSONObject()
        root.put("version", 1)
        root.put("exported_at", System.currentTimeMillis())
        val settings = JSONObject()
        settings.put("haptics", prefs.haptics)
        settings.put("sound", prefs.soundOnKey)
        settings.put("number_row", prefs.showNumberRow)
        settings.put("clipboard_enabled", prefs.clipboardEnabled)
        settings.put("clipboard_hours", prefs.clipboardRetentionHours)
        settings.put("model", prefs.model)
        settings.put("language", prefs.language)
        root.put("settings", settings)
        val snippets = JSONArray()
        for (snippet in SnippetStore.load(this)) snippets.put(snippet)
        root.put("snippets", snippets)
        val clipboard = JSONArray()
        for (entry in ClipStore.load(this, prefs.clipboardRetentionHours)) {
            clipboard.put(
                JSONObject()
                    .put("text", entry.text)
                    .put("ts", entry.ts)
                    .put("pinned", entry.pinned)
            )
        }
        root.put("clipboard", clipboard)
        return root
    }

    private fun applyBackup(root: JSONObject) {
        val settings = root.optJSONObject("settings")
        if (settings != null) {
            prefs.haptics = settings.optBoolean("haptics", prefs.haptics)
            prefs.soundOnKey = settings.optBoolean("sound", prefs.soundOnKey)
            prefs.showNumberRow = settings.optBoolean("number_row", prefs.showNumberRow)
            prefs.clipboardEnabled = settings.optBoolean("clipboard_enabled", prefs.clipboardEnabled)
            prefs.clipboardRetentionHours = settings.optInt("clipboard_hours", prefs.clipboardRetentionHours)
            prefs.model = settings.optString("model", prefs.model)
            prefs.language = settings.optString("language", prefs.language)
        }
        val snippets = root.optJSONArray("snippets")
        if (snippets != null) {
            val list = ArrayList<String>()
            for (i in 0 until snippets.length()) {
                val text = snippets.optString(i)
                if (text.isNotEmpty()) list.add(text)
            }
            SnippetStore.save(this, list)
        }
        val clipboard = root.optJSONArray("clipboard")
        if (clipboard != null) {
            val entries = ArrayList<ClipStore.Entry>()
            for (i in 0 until clipboard.length()) {
                val item = clipboard.optJSONObject(i) ?: continue
                entries.add(
                    ClipStore.Entry(
                        item.optLong("ts"),
                        item.optString("text"),
                        item.optLong("ts"),
                        item.optBoolean("pinned")
                    )
                )
            }
            ClipStore.save(this, entries)
        }
    }

    companion object {
        private const val REQ_EXPORT = 11
        private const val REQ_IMPORT = 12
    }
}
