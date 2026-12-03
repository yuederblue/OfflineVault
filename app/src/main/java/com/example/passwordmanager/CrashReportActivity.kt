package com.example.passwordmanager

import android.app.Activity
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.util.TypedValue
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/**
 * Ultra-minimal crash report screen that uses NO Compose, NO AppCompat, NO Material3.
 * Uses plain Android framework views + theme so it can render even when those libraries crash.
 */
class CrashReportActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val crashLog = intent.getStringExtra(EXTRA_LOG) ?: "（无崩溃日志）"

        val dp16 = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 16f, resources.displayMetrics).toInt()
        val dp8 = dp16 / 2

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp16, dp16 * 3, dp16, dp16)
            setBackgroundColor(Color.WHITE)
        }

        root.addView(TextView(this).apply {
            text = "应用崩溃了"
            setTextColor(Color.parseColor("#D32F2F"))
            textSize = 22f
            typeface = Typeface.DEFAULT_BOLD
            setPadding(0, 0, 0, dp8)
        })

        root.addView(TextView(this).apply {
            text = "请截图以下日志发给开发者："
            setTextColor(Color.DKGRAY)
            textSize = 14f
            setPadding(0, 0, 0, dp16)
        })

        val logView = TextView(this).apply {
            text = crashLog
            setTextColor(Color.BLACK)
            textSize = 11f
            typeface = Typeface.MONOSPACE
            setTextIsSelectable(true)
            setPadding(dp8, dp8, dp8, dp8)
            setBackgroundColor(Color.parseColor("#F5F5F5"))
        }

        root.addView(ScrollView(this).apply {
            addView(logView)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f
            )
        })

        root.addView(Button(this).apply {
            text = "清除日志并重试"
            setPadding(dp16, dp8, dp16, dp8)
            setOnClickListener {
                java.io.File(filesDir, VaultApp.CRASH_LOG_NAME).delete()
                VaultApp.pendingCrashLog = null
                val intent = packageManager.getLaunchIntentForPackage(packageName)
                if (intent != null) {
                    intent.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_ACTIVITY_CLEAR_TASK)
                    startActivity(intent)
                }
                finish()
            }
        })

        setContentView(root)
    }

    companion object {
        const val EXTRA_LOG = "crash_log"
    }
}
