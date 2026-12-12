package com.hossamalshazly.smartkeyboard

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.ViewGroup
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/** First screen: turn the keyboard on, pick it, allow the microphone. */
class SetupActivity : Activity() {

    private lateinit var status: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val scroll = ScrollView(this)
        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.setPadding(dp(24), dp(32), dp(24), dp(32))
        root.setBackgroundColor(Color.WHITE)
        scroll.addView(root)

        root.addView(title("كيبورد حسام الذكي"))
        root.addView(body("كيبورد عربي وإنجليزي، حافظة مشفّرة، سنِبتس، ومساعد Gemini بمفتاحك أنت."))

        status = body("")
        root.addView(status)

        root.addView(button("١. فعّل الكيبورد") {
            startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))
        })
        root.addView(button("٢. اختار الكيبورد") {
            val manager = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
            manager.showInputMethodPicker()
        })
        root.addView(button("٣. اسمح بالميكروفون للكتابة بالصوت") {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 10)
        })
        root.addView(button("الإعدادات") {
            startActivity(Intent(this, SettingsActivity::class.java))
        })

        root.addView(title("الخصوصية"))
        root.addView(
            body(
                "مفيش أي حاجة بتطلع من الموبايل غير الطلبات اللي أنت بتطلبها من المساعد، " +
                    "وبتروح لـ Google Gemini بمفتاحك. الحافظة والسنِبتس متشفّرين على الجهاز. " +
                    "الكيبورد مش بيقرأ الحافظة وقت ما بتكتب في خانة باسورد."
            )
        )
        setContentView(scroll)
    }

    override fun onResume() {
        super.onResume()
        val enabled = Settings.Secure.getString(
            contentResolver,
            Settings.Secure.ENABLED_INPUT_METHODS
        ).orEmpty().contains(packageName)
        val selected = Settings.Secure.getString(
            contentResolver,
            Settings.Secure.DEFAULT_INPUT_METHOD
        ).orEmpty().contains(packageName)
        status.text = when {
            !enabled -> "الحالة: مش مفعّل لسه."
            !selected -> "الحالة: مفعّل، بس مش مختار ككيبورد افتراضي."
            else -> "الحالة: شغال."
        }
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun title(text: String): TextView {
        val view = TextView(this)
        view.text = text
        view.textSize = 22f
        view.setPadding(0, dp(16), 0, dp(8))
        view.gravity = Gravity.START
        return view
    }

    private fun body(text: String): TextView {
        val view = TextView(this)
        view.text = text
        view.textSize = 15f
        view.setPadding(0, dp(8), 0, dp(8))
        return view
    }

    private fun button(text: String, onClick: () -> Unit): Button {
        val view = Button(this)
        view.text = text
        view.isAllCaps = false
        view.setOnClickListener { onClick() }
        view.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
        return view
    }
}
