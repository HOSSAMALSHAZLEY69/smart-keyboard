package com.hossamalshazly.smartkeyboard

import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Typeface
import android.media.AudioManager
import android.text.InputType
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.ExtractedTextRequest
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

/**
 * The keyboard itself. Arabic and English layouts, clipboard capture, snippets,
 * the Gemini assistant panel and voice typing all live in this service.
 */
class SmartKeyboardService : android.inputmethodservice.InputMethodService(), KeyboardHost {

    private lateinit var prefs: Prefs
    private var language = "ar"
    private var shifted = false
    private var symbols = false
    private var passwordField = false
    private var voice: VoiceInput? = null
    private var keyRows: LinearLayout? = null
    private var panel: PanelView? = null

    private val clipboardListener = ClipboardManager.OnPrimaryClipChangedListener { captureClip() }

    override fun onCreate() {
        super.onCreate()
        prefs = Prefs(this)
        language = prefs.language
        voice = VoiceInput(this)
        val manager = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        manager.addPrimaryClipChangedListener(clipboardListener)
    }

    override fun onDestroy() {
        val manager = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        manager.removePrimaryClipChangedListener(clipboardListener)
        voice?.stop()
        super.onDestroy()
    }

    override fun onCreateInputView(): View {
        val container = LinearLayout(this)
        container.orientation = LinearLayout.VERTICAL
        container.setBackgroundColor(getColor(R.color.kb_background))

        container.addView(buildToolStrip(), LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(40)))

        panel = PanelView(this, this)
        panel?.visibility = View.GONE
        container.addView(panel, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(250)))

        keyRows = LinearLayout(this)
        keyRows?.orientation = LinearLayout.VERTICAL
        container.addView(keyRows, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
        renderKeys()
        return container
    }

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        passwordField = info != null && isPasswordField(info)
        panel?.visibility = View.GONE
        renderKeys()
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        panel?.visibility = View.GONE
        voice?.stop()
        super.onFinishInputView(finishingInput)
    }

    override fun onEvaluateFullscreenMode(): Boolean = false

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun buildToolStrip(): View {
        val strip = LinearLayout(this)
        strip.orientation = LinearLayout.HORIZONTAL
        strip.setBackgroundColor(getColor(R.color.panel_background))
        val tools = listOf(
            "✨" to { openPanel(PanelView.TAB_ASSISTANT) },
            "📋" to { openPanel(PanelView.TAB_CLIPBOARD) },
            "🎙" to { startVoice() },
            "▦" to { openPanel(PanelView.TAB_SNIPPETS) }
        )
        tools.forEach { pair ->
            val label = pair.first
            val action = pair.second
            val button = TextView(this)
            button.text = label
            button.gravity = Gravity.CENTER
            button.textSize = 16f
            button.setTextColor(getColor(R.color.key_text))
            button.setOnClickListener {
                tapFeedback(button)
                action()
            }
            button.setOnLongClickListener {
                startActivity(Intent(this, SettingsActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                true
            }
            strip.addView(button, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f))
        }
        return strip
    }

    private fun renderKeys() {
        val rows = keyRows ?: return
        rows.removeAllViews()
        val layout = Layouts.rows(language, shifted, symbols, prefs.showNumberRow)
        for (index in layout.indices) {
            val keys = layout[index]
            val isNumberRow = prefs.showNumberRow && index == 0 && !symbols
            val height = if (isNumberRow) dp(38) else dp(48)
            val row = LinearLayout(this)
            row.orientation = LinearLayout.HORIZONTAL
            for (key in keys) {
                row.addView(buildKey(key, isNumberRow), LinearLayout.LayoutParams(0, height, key.weight))
            }
            rows.addView(row, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, height))
        }
    }

    private fun buildKey(key: Key, small: Boolean): View {
        val view = TextView(this)
        view.text = key.label
        view.gravity = Gravity.CENTER
        view.textSize = if (small) 14f else 19f
        view.isSingleLine = true
        view.typeface = if (key.type == KeyType.SHIFT && shifted) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        view.setTextColor(
            if (key.type == KeyType.CHAR) getColor(R.color.key_text) else getColor(R.color.key_text_muted)
        )
        val background = when (key.type) {
            KeyType.ENTER -> R.drawable.key_bg_accent
            KeyType.CHAR -> R.drawable.key_bg
            else -> R.drawable.key_bg_special
        }
        view.setBackgroundResource(background)
        view.setOnClickListener {
            tapFeedback(view)
            onKey(key)
        }
        if (key.type == KeyType.BACKSPACE) {
            view.setOnLongClickListener {
                currentInputConnection?.deleteSurroundingText(6, 0)
                true
            }
        }
        return view
    }

    private fun tapFeedback(view: View) {
        if (prefs.haptics) view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        if (prefs.soundOnKey) {
            val audio = getSystemService(Context.AUDIO_SERVICE) as AudioManager
            audio.playSoundEffect(AudioManager.FX_KEYPRESS_STANDARD, -1f)
        }
    }

    private fun onKey(key: Key) {
        val connection = currentInputConnection
        when (key.type) {
            KeyType.CHAR -> {
                var output = key.output
                if (language == "en" && shifted && output.length == 1 && output[0].isLetter()) {
                    output = output.uppercase()
                }
                connection?.commitText(output, 1)
                if (shifted && language == "en") {
                    shifted = false
                    renderKeys()
                }
            }
            KeyType.SHIFT -> {
                shifted = !shifted
                renderKeys()
            }
            KeyType.BACKSPACE -> connection?.deleteSurroundingText(1, 0)
            KeyType.SPACE -> connection?.commitText(" ", 1)
            KeyType.COMMA -> connection?.commitText(if (language == "ar") "،" else ",", 1)
            KeyType.ENTER -> {
                val action = currentInputEditorInfo?.imeOptions?.and(EditorInfo.IME_MASK_ACTION)
                    ?: EditorInfo.IME_ACTION_NONE
                val handled = action != EditorInfo.IME_ACTION_NONE &&
                    action != EditorInfo.IME_ACTION_UNSPECIFIED &&
                    sendDefaultEditorAction(true)
                if (!handled) connection?.commitText("\n", 1)
            }
            KeyType.LANG -> {
                language = if (language == "ar") "en" else "ar"
                prefs.language = language
                symbols = false
                shifted = false
                renderKeys()
            }
            KeyType.SYMBOLS -> {
                symbols = !symbols
                renderKeys()
            }
            KeyType.VOICE -> startVoice()
            KeyType.PANEL -> openPanel(PanelView.TAB_CLIPBOARD)
        }
    }

    private fun openPanel(tab: Int) {
        val view = panel ?: return
        if (view.visibility == View.VISIBLE) {
            view.visibility = View.GONE
        } else {
            view.visibility = View.VISIBLE
            view.show(tab)
        }
    }

    private fun startVoice() {
        voice?.start(
            onResult = { text -> commit(text) },
            onError = { message -> toast(message) },
            onPartial = { }
        )
    }

    private fun toast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }

    private fun captureClip() {
        if (!prefs.clipboardEnabled || passwordField) return
        val manager = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        if (!manager.hasPrimaryClip()) return
        val clip = manager.primaryClip ?: return
        if (clip.itemCount == 0) return
        val text = clip.getItemAt(0).coerceToText(this)?.toString().orEmpty()
        if (text.isBlank()) return
        ClipStore.add(this, text, prefs.clipboardRetentionHours)
    }

    private fun isPasswordField(info: EditorInfo): Boolean {
        val variation = info.inputType and InputType.TYPE_MASK_VARIATION
        return when (info.inputType and InputType.TYPE_MASK_CLASS) {
            InputType.TYPE_CLASS_TEXT -> variation == InputType.TYPE_TEXT_VARIATION_PASSWORD ||
                variation == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD ||
                variation == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD
            InputType.TYPE_CLASS_NUMBER -> variation == InputType.TYPE_NUMBER_VARIATION_PASSWORD
            else -> false
        }
    }

    // KeyboardHost

    override fun prefs(): Prefs = prefs

    override fun commit(text: String) {
        currentInputConnection?.commitText(text, 1)
    }

    override fun fieldText(): String {
        val connection = currentInputConnection ?: return ""
        val selected = connection.getSelectedText(0)
        if (!selected.isNullOrEmpty()) return selected.toString()
        val extracted = connection.getExtractedText(ExtractedTextRequest(), 0)
        if (extracted?.text != null) return extracted.text.toString()
        return connection.getSurroundingText(2000, 2000, 0)?.toString().orEmpty()
    }

    override fun replaceField(text: String) {
        val connection = currentInputConnection ?: return
        val extracted = connection.getExtractedText(ExtractedTextRequest(), 0)
        if (extracted != null && extracted.text != null) {
            connection.setSelection(extracted.startOffset, extracted.startOffset + extracted.text.length)
        }
        connection.commitText(text, 1)
    }

    override fun closePanel() {
        panel?.visibility = View.GONE
    }

    override fun openSettings() {
        startActivity(Intent(this, SettingsActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
