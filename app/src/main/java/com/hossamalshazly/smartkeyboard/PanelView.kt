package com.hossamalshazly.smartkeyboard

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.os.Handler
import android.os.Looper
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

/** What the panel needs from the keyboard that hosts it. */
interface KeyboardHost {
    fun prefs(): Prefs
    fun commit(text: String)
    fun fieldText(): String
    fun replaceField(text: String)
    fun closePanel()
    fun openSettings()
}

/**
 * The panel that drops down over the keys: clipboard history, snippets and the
 * Gemini assistant. It is a plain view inside the keyboard window, so it never
 * opens another app.
 */
class PanelView(context: Context, private val host: KeyboardHost) : LinearLayout(context) {

    companion object {
        const val TAB_CLIPBOARD = 0
        const val TAB_SNIPPETS = 1
        const val TAB_ASSISTANT = 2
    }

    private val tabsBar = LinearLayout(context)
    private val content = LinearLayout(context)
    private val main = Handler(Looper.getMainLooper())
    private var currentTab = TAB_CLIPBOARD
    private var busy = false

    init {
        orientation = VERTICAL
        setBackgroundColor(context.getColor(R.color.panel_background))
        tabsBar.orientation = HORIZONTAL
        addView(tabsBar, LayoutParams(LayoutParams.MATCH_PARENT, dp(44)))
        content.orientation = VERTICAL
        val scroll = ScrollView(context)
        scroll.addView(content, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        addView(scroll, LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f))
        buildTabs()
        show(TAB_CLIPBOARD)
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun buildTabs() {
        tabsBar.removeAllViews()
        val titles = listOf("📋 " + "الحافظة", "✂ " + "السنِبتس", "✨ " + "المساعد")
        titles.forEachIndexed { index, title ->
            val tab = TextView(context)
            tab.text = title
            tab.gravity = Gravity.CENTER
            tab.textSize = 13f
            tab.setTextColor(context.getColor(R.color.key_text))
            tab.setBackgroundColor(
                if (index == currentTab) context.getColor(R.color.key_special) else Color.TRANSPARENT
            )
            tab.setOnClickListener { show(index) }
            tabsBar.addView(tab, LayoutParams(0, LayoutParams.MATCH_PARENT, 1f))
        }
    }

    fun show(tab: Int) {
        currentTab = tab
        buildTabs()
        content.removeAllViews()
        when (tab) {
            TAB_CLIPBOARD -> showClipboard()
            TAB_SNIPPETS -> showSnippets()
            TAB_ASSISTANT -> showAssistant()
        }
    }

    private fun label(text: String, size: Float = 13f, color: Int = R.color.key_text_muted): TextView {
        val view = TextView(context)
        view.text = text
        view.textSize = size
        view.setTextColor(context.getColor(color))
        view.setPadding(dp(12), dp(8), dp(12), dp(8))
        return view
    }

    private fun actionButton(text: String, onClick: () -> Unit): Button {
        val button = Button(context)
        button.text = text
        button.textSize = 12f
        button.isAllCaps = false
        button.setBackgroundColor(context.getColor(R.color.key_special))
        button.setTextColor(context.getColor(R.color.key_text))
        button.setOnClickListener { onClick() }
        return button
    }

    private fun showClipboard() {
        val prefs = host.prefs()
        val entries = ClipStore.load(context, prefs.clipboardRetentionHours)
        content.addView(label("كل ما نسخته آخر ${prefs.clipboardRetentionHours} ساعة. المثبّت مش بيتمسح."))
        if (entries.isEmpty()) {
            content.addView(label("فاضي. انسخ أي حاجة وهتلاقيها هنا."))
        }
        entries.forEach { entry ->
            val row = LinearLayout(context)
            row.orientation = HORIZONTAL
            row.setPadding(dp(8), dp(4), dp(8), dp(4))
            val text = TextView(context)
            text.text = if (entry.pinned) "📌 " + entry.text else entry.text
            text.textSize = 13f
            text.maxLines = 2
            text.setTextColor(context.getColor(R.color.key_text))
            text.setPadding(dp(6), dp(10), dp(6), dp(10))
            text.setOnClickListener {
                host.commit(entry.text)
                host.closePanel()
            }
            row.addView(text, LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
            row.addView(actionButton(if (entry.pinned) " unpin " else " pin ") {
                ClipStore.togglePin(context, entry.id, prefs.clipboardRetentionHours)
                show(TAB_CLIPBOARD)
            }, LayoutParams(LayoutParams.WRAP_CONTENT, dp(38)))
            row.addView(actionButton("✕") {
                ClipStore.delete(context, entry.id, prefs.clipboardRetentionHours)
                show(TAB_CLIPBOARD)
            }, LayoutParams(LayoutParams.WRAP_CONTENT, dp(38)))
            content.addView(row)
        }
        content.addView(actionButton("امسح كل غير المثبّت") {
            val kept = ClipStore.load(context, prefs.clipboardRetentionHours).filter { it.pinned }
            ClipStore.save(context, kept)
            show(TAB_CLIPBOARD)
        })
    }

    private fun showSnippets() {
        val snippets = SnippetStore.load(context)
        content.addView(actionButton("احفظ النص اللي في الخانة كسنِبت") {
            val text = host.fieldText().trim()
            if (text.isEmpty()) {
                Toast.makeText(context, "الخانة فاضية", Toast.LENGTH_SHORT).show()
            } else {
                SnippetStore.add(context, text)
                show(TAB_SNIPPETS)
            }
        })
        if (snippets.isEmpty()) {
            content.addView(label("مفيش سنِبتس محفوظة لسه."))
        }
        snippets.forEach { snippet ->
            val row = LinearLayout(context)
            row.orientation = HORIZONTAL
            val text = TextView(context)
            text.text = snippet
            text.textSize = 13f
            text.maxLines = 3
            text.setTextColor(context.getColor(R.color.key_text))
            text.setPadding(dp(12), dp(10), dp(6), dp(10))
            text.setOnClickListener {
                host.commit(snippet)
                host.closePanel()
            }
            row.addView(text, LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
            row.addView(actionButton("✕") {
                SnippetStore.remove(context, snippet)
                show(TAB_SNIPPETS)
            }, LayoutParams(LayoutParams.WRAP_CONTENT, dp(38)))
            content.addView(row)
        }
    }

    private fun showAssistant() {
        val prefs = host.prefs()
        val result = TextView(context)
        result.textSize = 14f
        result.setTextColor(context.getColor(R.color.key_text))
        result.setPadding(dp(12), dp(10), dp(12), dp(10))
        result.setTextIsSelectable(true)
        val engine = label("الموديل: " + (prefs.model.ifBlank { "تلقائي" }))
        val instruction = EditText(context)
        instruction.hint = "تعليمات إضافية (اختياري)"
        instruction.textSize = 13f
        instruction.inputType = InputType.TYPE_CLASS_TEXT
        instruction.setSingleLine(false)
        instruction.setTextColor(context.getColor(R.color.key_text))
        instruction.setHintTextColor(context.getColor(R.color.key_text_muted))

        fun run(task: GeminiClient.Task) {
            if (busy) return
            val key = prefs.geminiKey
            if (key.isBlank()) {
                result.text = "محتاج مفتاح Gemini. افتح الإعدادات وحطّه."
                return
            }
            val source = host.fieldText()
            if (source.isBlank() && task != GeminiClient.Task.ASK) {
                result.text = "الخانة فاضية، اكتب حاجة الأول."
                return
            }
            busy = true
            result.text = "بيفكر…"
            val model = GeminiClient.resolveModel(prefs)
            engine.text = "الموديل: $model"
            val (system, prompt) = GeminiClient.promptFor(task, source, instruction.text.toString())
            Thread {
                val output = try {
                    GeminiClient.generate(key, model, prompt, system)
                } catch (e: Exception) {
                    "خطأ: " + (e.message ?: "مش معروف")
                }
                main.post {
                    busy = false
                    result.text = output
                }
            }.start()
        }

        val actions = LinearLayout(context)
        actions.orientation = HORIZONTAL
        actions.addView(actionButton("ترجمة") { run(GeminiClient.Task.TRANSLATE) }, LayoutParams(0, dp(40), 1f))
        actions.addView(actionButton("إعادة صياغة") { run(GeminiClient.Task.REWRITE) }, LayoutParams(0, dp(40), 1f))
        actions.addView(actionButton("تلخيص") { run(GeminiClient.Task.SUMMARY) }, LayoutParams(0, dp(40), 1f))
        actions.addView(actionButton("رد") { run(GeminiClient.Task.REPLY) }, LayoutParams(0, dp(40), 1f))

        content.addView(engine)
        content.addView(actions)
        content.addView(instruction, LayoutParams(LayoutParams.MATCH_PARENT, dp(48)))
        content.addView(actionButton("اسأل") { run(GeminiClient.Task.ASK) }, LayoutParams(LayoutParams.MATCH_PARENT, dp(40)))
        content.addView(result)
        val buttons = LinearLayout(context)
        buttons.orientation = HORIZONTAL
        buttons.addView(actionButton("حط النتيجة") {
            if (result.text.isNotBlank() && !result.text.startsWith("خطأ") && result.text != "بيفكر…") {
                host.replaceField(result.text.toString())
                host.closePanel()
            }
        }, LayoutParams(0, dp(42), 1f))
        buttons.addView(actionButton("إعدادات") { host.openSettings() }, LayoutParams(0, dp(42), 1f))
        buttons.addView(actionButton("اقفل") { host.closePanel() }, LayoutParams(0, dp(42), 1f))
        content.addView(buttons)
    }
}
