package com.zenith.focus

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.os.CountDownTimer
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

/** Shown after a blocked app is closed. Built in code so it needs no layout file. */
class BlockedActivity : Activity() {
    private var timer: CountDownTimer? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val why = intent.getStringExtra("why") ?: "Focus mode is on"
        val app = intent.getStringExtra("app") ?: ""
        val pkg = intent.getStringExtra("pkg") ?: ""
        val pause = intent.getBooleanExtra("pause", false) && pkg.isNotEmpty()
        val until = Prefs.untilMs(this)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.parseColor("#0D0D0D"))
            setPadding(64, 64, 64, 64)
        }
        fun tv(text: String, size: Float, color: String, bold: Boolean = false) = TextView(this).apply {
            this.text = text
            textSize = size
            setTextColor(Color.parseColor(color))
            gravity = Gravity.CENTER
            if (bold) setTypeface(typeface, Typeface.BOLD)
            setPadding(0, 12, 0, 12)
        }
        root.addView(tv(if (pause) "Take a breath" else "Stay with it", 30f, "#82D65C", true))
        root.addView(tv(if (app.isNotEmpty()) (if (pause) "You were about to open $app" else "$app is blocked") else "That app is blocked", 18f, "#F4F6F1"))
        root.addView(tv(why, 15f, "#8E938A"))
        if (until > System.currentTimeMillis()) {
            val mins = ((until - System.currentTimeMillis()) / 60000L).toInt() + 1
            root.addView(tv("$mins min left in this round", 15f, "#FFD640"))
        }
        val btn = Button(this).apply {
            text = "Back to Zenith"
            setOnClickListener {
                startActivity(Intent(this@BlockedActivity, MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP))
                finish()
            }
        }
        root.addView(btn, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT))

        if (pause) {
            val open = Button(this).apply {
                isEnabled = false
                text = "Wait 10s"
                setOnClickListener {
                    Prefs.allowFor(this@BlockedActivity, pkg, 5 * 60 * 1000L)
                    val launch = packageManager.getLaunchIntentForPackage(pkg)
                    if (launch != null) startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    finish()
                }
            }
            root.addView(open, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT))
            timer = object : CountDownTimer(10000L, 1000L) {
                override fun onTick(ms: Long) {
                    open.text = "Wait ${ms / 1000 + 1}s"
                }

                override fun onFinish() {
                    open.isEnabled = true
                    open.text = "Open anyway (5 min)"
                }
            }.start()
        }
        setContentView(root)
    }

    override fun onDestroy() {
        timer?.cancel()
        super.onDestroy()
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        finish()
    }
}
