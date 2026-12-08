package com.notchisland

import android.app.Activity
import android.graphics.Color
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView

class GlitchActivity : Activity() {
    private val handler = Handler(Looper.getMainLooper())
    private lateinit var slider: SeekBar
    private lateinit var valueLabel: TextView
    private lateinit var preview: TextView
    private var level = 0
    private var direction = 1
    private var userAdjusting = false
    private var resumeAt = 0L

    private val autoMove = object : Runnable {
        override fun run() {
            if (!userAdjusting && System.currentTimeMillis() >= resumeAt) {
                level += direction * 3
                if (level >= 100) { level = 100; direction = -1 }
                if (level <= 0) { level = 0; direction = 1 }
                slider.progress = level
                renderLevel()
            }
            handler.postDelayed(this, 90L)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(9, 10, 18)
        window.navigationBarColor = Color.rgb(9, 10, 18)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(28, 32, 28, 32)
            setBackgroundColor(Color.rgb(9, 10, 18))
        }
        val title = TextView(this).apply {
            text = "CONNECTION GLITCH"
            textSize = 22f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
        }
        val subtitle = TextView(this).apply {
            text = "Visual simulation only — call audio is unchanged"
            textSize = 13f
            setTextColor(Color.LTGRAY)
            gravity = Gravity.CENTER
            setPadding(0, 12, 0, 28)
        }
        valueLabel = TextView(this).apply {
            textSize = 18f
            setTextColor(Color.rgb(0, 230, 255))
            gravity = Gravity.CENTER
        }
        slider = SeekBar(this).apply {
            max = 100
            progress = 0
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                    level = progress
                    renderLevel()
                    if (fromUser) resumeAt = System.currentTimeMillis() + 5000L
                }
                override fun onStartTrackingTouch(seekBar: SeekBar?) { userAdjusting = true }
                override fun onStopTrackingTouch(seekBar: SeekBar?) {
                    userAdjusting = false
                    resumeAt = System.currentTimeMillis() + 5000L
                }
            })
        }
        preview = TextView(this).apply {
            textSize = 17f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(16, 34, 16, 34)
            text = "SIGNAL PREVIEW"
        }
        val close = TextView(this).apply {
            text = "DONE"
            textSize = 14f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(28, 16, 28, 16)
            setBackgroundColor(Color.rgb(45, 75, 130))
            setOnClickListener { finish() }
        }
        root.addView(title)
        root.addView(subtitle)
        root.addView(valueLabel)
        root.addView(slider, LinearLayout.LayoutParams(-1, -2))
        root.addView(preview, LinearLayout.LayoutParams(-1, 0, 1f))
        root.addView(close)
        setContentView(root)
        renderLevel()
        handler.post(autoMove)
    }

    private fun renderLevel() {
        valueLabel.text = "GLITCH INTENSITY  $level%"
        val blocks = when {
            level < 20 -> "||||||||||"
            level < 45 -> "||  |||  ||  ||"
            level < 70 -> "|||   |  ||  |   ||"
            else -> "|  || |   |||  | ||   |"
        }
        preview.text = if (level == 0) "SIGNAL PREVIEW\nStable" else "SIGNAL PREVIEW\n$blocks\n$level% visual distortion"
        preview.alpha = 1f - (level / 500f)
    }

    override fun onDestroy() {
        handler.removeCallbacks(autoMove)
        super.onDestroy()
    }
}
