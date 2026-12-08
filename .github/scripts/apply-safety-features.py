from pathlib import Path
import shutil

root = Path("NotchIsland/app/src/main/java/com/notchisland")
patch = Path(".github/patches/SafetyActivity.kt")
(root / "SafetyActivity.kt").parent.mkdir(parents=True, exist_ok=True)
shutil.copyfile(patch, root / "SafetyActivity.kt")

def edit(path, old, new, label):
    p = root / path
    s = p.read_text(encoding="utf-8")
    if new in s:
        return
    if old not in s:
        raise SystemExit(f"Could not find patch anchor: {label}")
    p.write_text(s.replace(old, new, 1), encoding="utf-8")

edit("Views.kt",
'''    var onSwipeUp: (() -> Unit)? = null
''',
'''    var onSwipeUp: (() -> Unit)? = null
    var onSwipeDown: (() -> Unit)? = null
    var onMultiTap: ((Int) -> Unit)? = null
''', "gesture callbacks")

edit("Views.kt",
'''    private var lastTap = 0L
''',
'''    private var pendingTapCount = 0
''', "tap counter")

edit("Views.kt",
'''    private val singleTap = Runnable { onTap?.invoke() }
''',
'''    private val singleTap = Runnable {
        val count = pendingTapCount
        pendingTapCount = 0
        when {
            count >= 7 -> onMultiTap?.invoke(7)
            count >= 5 -> onMultiTap?.invoke(5)
            count >= 2 -> onDoubleTap?.invoke()
            count == 1 -> onTap?.invoke()
        }
    }
''', "tap dispatch")

edit("Views.kt",
'''        return dy < -slop * 2 && abs(dy) > abs(dx)
''',
'''        return (dy < -slop * 2 || dy > slop * 2) && abs(dy) > abs(dx)
''', "vertical swipe interception")

edit("Views.kt",
'''                } else if (dy < -slop * 2 && abs(dy) > abs(dx)) {
                    onSwipeUp?.invoke()
                } else if (abs(dx) < slop && abs(dy) < slop) {
''',
'''                } else if (dy < -slop * 2 && abs(dy) > abs(dx)) {
                    onSwipeUp?.invoke()
                } else if (dy > slop * 2 && abs(dy) > abs(dx)) {
                    onSwipeDown?.invoke()
                } else if (abs(dx) < slop && abs(dy) < slop) {
''', "down swipe dispatch")

edit("Views.kt",
'''    private fun tapped() {
        val now = SystemClock.uptimeMillis()
        if (onDoubleTap != null && now - lastTap < 280L) {
            lastTap = 0L
            ui.removeCallbacks(singleTap)
            onDoubleTap?.invoke()
        } else {
            lastTap = now
            if (onDoubleTap != null) ui.postDelayed(singleTap, 280L) else onTap?.invoke()
        }
    }
''',
'''    private fun tapped() {
        pendingTapCount++
        ui.removeCallbacks(singleTap)
        // Wait for the rapid-tap sequence to finish so 5 and 7 taps are distinguishable.
        ui.postDelayed(singleTap, 430L)
    }
''', "rapid tap recognizer")

edit("Island.kt",
'''        root.onSwipeUp = { onSwipeUp() }
''',
'''        root.onSwipeUp = { onSwipeUp() }
        root.onSwipeDown = { onSwipeDown() }
        root.onMultiTap = { taps ->
            when (taps) {
                5 -> launchSafety("location")
                7 -> launchSafety("fake_call")
            }
        }
''', "island gesture wiring")

edit("Island.kt",
'''    fun clearCall(key: String) {
        main.post {
            if (call?.key == key) {
                call = null
                render()
            }
        }
    }
''',
'''    fun clearCall(key: String) {
        main.post {
            if (call?.key == key) {
                call = null
                card = Card(
                    key = "call-ended-glitch",
                    icon = null,
                    title = "C0NN3CT10N L0ST",
                    text = "Call ended · connection interrupted",
                    buttons = listOf(Btn("Dismiss", 0xFF4D8DFF.toInt(), 0) {}),
                    holdMs = 0L
                )
                render()
            }
        }
    }
''', "call-ended island glitch")

edit("Island.kt",
'''    private fun onSwipeUp() {
''',
'''    private fun launchSafety(mode: String) {
        try {
            ctx.startActivity(
                Intent(ctx, SafetyActivity::class.java)
                    .putExtra("mode", mode)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        } catch (_: Exception) {
            Toast.makeText(ctx, "Open Notch Island to use this safety shortcut.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun onSwipeDown() {
        if (mode != Mode.SMALL) return
        card = Card(
            key = "island-expanded",
            icon = null,
            title = "Notch Island",
            text = "Quick safety actions",
            buttons = listOf(
                Btn("Share location", 0xFF3478F6.toInt(), 0) { launchSafety("location") },
                Btn("Fake incoming call", 0xFF30B566.toInt(), 0) { launchSafety("fake_call") },
                Btn("Close", 0xFF555555.toInt(), 0) {}
            ),
            holdMs = 0L
        )
        render()
    }

    private fun onSwipeUp() {
''', "expanded island panel")

edit("Scores.kt",
'''            val latest = try {
                requestGames(option).firstOrNull { it.id == game.id }
                    ?: requestGames(option).firstOrNull {
                        it.homeAbbr.equals(game.homeAbbr, true) && it.awayAbbr.equals(game.awayAbbr, true)
                    }
            } catch (_: Exception) { null }
''',
'''            val latest = try {
                val games = requestGames(option)
                games.firstOrNull { it.id == game.id }
                    ?: games.firstOrNull {
                        it.homeAbbr.equals(game.homeAbbr, true) && it.awayAbbr.equals(game.awayAbbr, true)
                    }
            } catch (_: Exception) { null }
''', "single scoreboard request per poll")

edit("Scores.kt",
'''main.postDelayed(this, if (updated.isLive) 18000L else 60000L)''',
'''main.postDelayed(this, if (updated.isLive) 15000L else 120000L)''',
"adaptive score polling interval")

manifest = Path("NotchIsland/app/src/main/AndroidManifest.xml")
m = manifest.read_text(encoding="utf-8")
if "android.permission.ACCESS_FINE_LOCATION" not in m:
    m = m.replace(
        '    <uses-permission android:name="android.permission.READ_PHONE_STATE" />',
        '    <uses-permission android:name="android.permission.READ_PHONE_STATE" />\n'
        '    <uses-permission android:name="android.permission.ACCESS_COARSE_LOCATION" />\n'
        '    <uses-permission android:name="android.permission.ACCESS_FINE_LOCATION" />',
        1
    )
if 'android:name=".SafetyActivity"' not in m:
    anchor = '''        <activity
            android:name=".ReplyActivity"
'''
    activity = '''        <activity
            android:name=".SafetyActivity"
            android:exported="false"
            android:excludeFromRecents="true"
            android:theme="@android:style/Theme.DeviceDefault.NoActionBar" />

'''
    if anchor not in m:
        raise SystemExit("Could not find manifest activity anchor")
    m = m.replace(anchor, activity + anchor, 1)
manifest.write_text(m, encoding="utf-8")

print("Applied safety gestures, contact location sharing, fake-call simulation, call-ended card, and adaptive score polling.")


# Add a triple-tap, automatically moving visual-only glitch slider.
glitch_patch = Path(".github/patches/GlitchActivity.kt")
shutil.copyfile(glitch_patch, root / "GlitchActivity.kt")

edit("Views.kt",
'''            count >= 5 -> onMultiTap?.invoke(5)
            count >= 2 -> onDoubleTap?.invoke()
''',
'''            count >= 5 -> onMultiTap?.invoke(5)
            count >= 3 -> onMultiTap?.invoke(3)
            count >= 2 -> onDoubleTap?.invoke()
''', "triple-tap dispatch")

edit("Island.kt",
'''            when (taps) {
                5 -> launchSafety("location")
                7 -> launchSafety("fake_call")
            }
''',
'''            when (taps) {
                3 -> if (call != null) launchGlitchSlider()
                5 -> launchSafety("location")
                7 -> launchSafety("fake_call")
            }
''', "triple-tap call slider")

edit("Island.kt",
'''    private fun launchSafety(mode: String) {
''',
'''    private fun launchGlitchSlider() {
        try {
            ctx.startActivity(
                Intent(ctx, GlitchActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        } catch (_: Exception) {
            Toast.makeText(ctx, "Could not open the visual glitch slider.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun launchSafety(mode: String) {
''', "glitch slider launcher")

if 'android:name=".GlitchActivity"' not in m:
    anchor = '''        <activity
            android:name=".SafetyActivity"
'''
    activity = '''        <activity
            android:name=".GlitchActivity"
            android:exported="false"
            android:theme="@android:style/Theme.DeviceDefault.NoActionBar" />

'''
    if anchor not in m:
        raise SystemExit("Could not find manifest SafetyActivity anchor")
    m = m.replace(anchor, activity + anchor, 1)
    manifest.write_text(m, encoding="utf-8")

print("Added triple-tap call shortcut with a self-moving, manually adjustable visual-only 0–100 glitch slider.")
