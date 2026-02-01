package com.example.laingame

import android.content.res.Configuration
import android.graphics.Color
import android.media.AudioManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.MotionEvent
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import androidx.appcompat.app.AppCompatActivity
import androidx.constraintlayout.widget.ConstraintLayout

class MainActivity : AppCompatActivity() {

    private lateinit var webView: WebView
    private lateinit var gamepadOverlay: ConstraintLayout
    private var isMoveEnabled = false
    
    private val hideHandler = Handler(Looper.getMainLooper())
    private val hideRunnable = Runnable {
        gamepadOverlay.visibility = View.GONE
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        // Make Fullscreen
        window.setDecorFitsSystemWindows(false)
        val controller = window.insetsController
        if (controller != null) {
            controller.hide(WindowInsets.Type.statusBars() or WindowInsets.Type.navigationBars())
            controller.systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }

        webView = findViewById(R.id.webView)
        gamepadOverlay = findViewById(R.id.gamepadOverlay)

        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            allowFileAccess = true
            allowContentAccess = true
            mediaPlaybackRequiresUserGesture = false
        }
        webView.webViewClient = WebViewClient()

        webView.setLayerType(View.LAYER_TYPE_HARDWARE, null)
        
        // Restore last URL or load default
        val prefs = getSharedPreferences("app_prefs", MODE_PRIVATE)
        val lastUrl = prefs.getString("last_url", "https://3d.laingame.net")
        webView.loadUrl(lastUrl ?: "https://3d.laingame.net/game.html")

        webView.isFocusable = true
        webView.isFocusableInTouchMode = true
        webView.requestFocus()

        setupGamepad()
        setupToggleMove()
        setupAutoHide()
    }

    override fun onResume() {
        super.onResume()
        webView.onResume()
        webView.resumeTimers()
        muteApp(false)
    }

    override fun onPause() {
        super.onPause()
        webView.onPause()
        webView.pauseTimers()
        muteApp(true)
        
        // Save current URL
        val prefs = getSharedPreferences("app_prefs", MODE_PRIVATE)
        prefs.edit().putString("last_url", webView.url).apply()
    }

    private fun muteApp(mute: Boolean) {
        val am = getSystemService(AUDIO_SERVICE) as AudioManager
        val flag = if (mute) AudioManager.ADJUST_MUTE else AudioManager.ADJUST_UNMUTE
        am.adjustStreamVolume(AudioManager.STREAM_MUSIC, flag, 0)
    }

    private fun setupAutoHide() {
        resetHideTimer()
    }

    private fun resetHideTimer() {
        hideHandler.removeCallbacks(hideRunnable)
        if (gamepadOverlay.visibility != View.VISIBLE) {
            gamepadOverlay.visibility = View.VISIBLE
        }
        hideHandler.postDelayed(hideRunnable, 5000)
    }

    override fun dispatchTouchEvent(ev: MotionEvent?): Boolean {
        resetHideTimer()
        return super.dispatchTouchEvent(ev)
    }

    private fun setupToggleMove() {
        val btnToggleMove = findViewById<Button>(R.id.btnToggleMove)
        restorePosition(btnToggleMove, "btnToggleMove")

        btnToggleMove.setOnTouchListener(object : View.OnTouchListener {
            var startX = 0f
            var startY = 0f
            var isDraggingEdit = false
            val longPressHandler = Handler(Looper.getMainLooper())
            val longPressRunnable = Runnable {
                isDraggingEdit = true
            }

            override fun onTouch(v: View, event: MotionEvent): Boolean {
                when (event.action) {
                    MotionEvent.ACTION_DOWN -> {
                        startX = v.translationX - event.rawX
                        startY = v.translationY - event.rawY
                        isDraggingEdit = false
                        longPressHandler.postDelayed(longPressRunnable, 500)
                    }
                    MotionEvent.ACTION_MOVE -> {
                        if (isDraggingEdit) {
                            v.translationX = event.rawX + startX
                            v.translationY = event.rawY + startY
                        }
                    }
                    MotionEvent.ACTION_UP -> {
                        longPressHandler.removeCallbacks(longPressRunnable)
                        if (isDraggingEdit) {
                            savePosition("btnToggleMove", v.translationX, v.translationY)
                        } else {
                            // Regular click - Toggle Move Mode
                            isMoveEnabled = !isMoveEnabled
                            if (isMoveEnabled) {
                                btnToggleMove.setBackgroundColor(Color.RED)
                            } else {
                                btnToggleMove.setBackgroundColor(Color.TRANSPARENT)
                            }
                            v.performClick()
                        }
                        return true
                    }
                    MotionEvent.ACTION_CANCEL -> {
                        longPressHandler.removeCallbacks(longPressRunnable)
                    }
                }
                return true
            }
        })
    }

    private fun setupGamepad() {
        val buttons = mapOf(
            R.id.btnUp to Pair(KEY_ARROW_UP, "btnUp"),
            R.id.btnDown to Pair(KEY_ARROW_DOWN, "btnDown"),
            R.id.btnLeft to Pair(KEY_ARROW_LEFT, "btnLeft"),
            R.id.btnRight to Pair(KEY_ARROW_RIGHT, "btnRight"),
            R.id.btnTriangle to Pair(KEY_D, "btnTriangle"),
            R.id.btnCircle to Pair(KEY_X, "btnCircle"),
            R.id.btnCross to Pair(KEY_Z, "btnCross"),
            R.id.btnSquare to Pair(KEY_S, "btnSquare"),
            R.id.btnL1 to Pair(KEY_W, "btnL1"),
            R.id.btnL2 to Pair(KEY_E, "btnL2"),
            R.id.btnR1 to Pair(KEY_R, "btnR1"),
            R.id.btnR2 to Pair(KEY_Q, "btnR2"),
            R.id.btnSelect to Pair(KEY_C, "btnSelect"),
            R.id.btnStart to Pair(KEY_V, "btnStart"),
            R.id.btnExtra1 to Pair(KEY_J, "btnExtra1"),
            R.id.btnExtra2 to Pair(KEY_K, "btnExtra2")
        )

        buttons.forEach { (id, pair) ->
            val button = findViewById<Button>(id)
            bindAndMakeDraggable(button, pair.first, pair.second)
        }
    }

    private fun bindAndMakeDraggable(view: Button, key: VirtualKey, tag: String) {
        restorePosition(view, tag)
        
        view.setOnTouchListener(object : View.OnTouchListener {
            var startX = 0f
            var startY = 0f

            override fun onTouch(v: View, event: MotionEvent): Boolean {
                when (event.action) {
                    MotionEvent.ACTION_DOWN -> {
                        startX = v.translationX - event.rawX
                        startY = v.translationY - event.rawY
                        if (!isMoveEnabled) {
                            sendKey(key.key, key.code, key.keyCode, "keydown")
                        }
                    }
                    MotionEvent.ACTION_MOVE -> {
                        if (isMoveEnabled) {
                            v.translationX = event.rawX + startX
                            v.translationY = event.rawY + startY
                        }
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        if (isMoveEnabled) {
                            savePosition(tag, v.translationX, v.translationY)
                        } else {
                            sendKey(key.key, code = key.code, keyCode = key.keyCode, type = "keyup")
                        }
                        v.performClick()
                    }
                }
                return true
            }
        })
    }

    private fun getOrientationKey(): String {
        return if (resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE) "land" else "port"
    }

    private fun savePosition(id: String, tx: Float, ty: Float) {
        val prefs = getSharedPreferences("gamepad", MODE_PRIVATE)
        val orient = getOrientationKey()
        prefs.edit()
            .putFloat("${id}_${orient}_tx", tx)
            .putFloat("${id}_${orient}_ty", ty)
            .apply()
    }

    private fun restorePosition(view: View, id: String) {
        val prefs = getSharedPreferences("gamepad", MODE_PRIVATE)
        view.post {
            val orient = getOrientationKey()
            // Default to 0f (initial XML position) if no custom position is saved for this orientation
            view.translationX = prefs.getFloat("${id}_${orient}_tx", 0f)
            view.translationY = prefs.getFloat("${id}_${orient}_ty", 0f)
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        
        // Restore all positions for the new orientation. 
        // Buttons with no saved layout for this orientation will snap back to their "initial" (XML) positions.
        val buttonIds = listOf(
            "btnUp", "btnDown", "btnLeft", "btnRight",
            "btnTriangle", "btnCircle", "btnCross", "btnSquare",
            "btnL1", "btnL2", "btnR1", "btnR2",
            "btnSelect", "btnStart", "btnExtra1", "btnExtra2",
            "btnToggleMove"
        )
        
        buttonIds.forEach { id ->
            val resId = resources.getIdentifier(id, "id", packageName)
            if (resId != 0) {
                restorePosition(findViewById(resId), id)
            }
        }
    }

    private fun sendKey(key: String, code: String, keyCode: Int, type: String) {
        val js = """
        (function() {
            const event = new KeyboardEvent('$type', {
                key: '$key',
                code: '$code',
                keyCode: $keyCode,
                which: $keyCode,
                bubbles: true,
                cancelable: true
            });
            window.dispatchEvent(event);
            document.dispatchEvent(event);
        })();
    """
        webView.evaluateJavascript(js, null)
    }

    data class VirtualKey(
        val key: String,
        val code: String,
        val keyCode: Int
    )

    private val KEY_ARROW_UP = VirtualKey("ArrowUp", "ArrowUp", 38)
    private val KEY_ARROW_DOWN = VirtualKey("ArrowDown", "ArrowDown", 40)
    private val KEY_ARROW_LEFT = VirtualKey("ArrowLeft", "ArrowLeft", 37)
    private val KEY_ARROW_RIGHT = VirtualKey("ArrowRight", "ArrowRight", 39)

    private val KEY_W = VirtualKey("w", "KeyW", 87)
    private val KEY_E = VirtualKey("e", "KeyE", 69)
    private val KEY_R = VirtualKey("r", "KeyR", 82)
    private val KEY_Q = VirtualKey("q", "KeyQ", 81)

    private val KEY_X = VirtualKey("x", "KeyX", 88)
    private val KEY_Z = VirtualKey("z", "KeyZ", 90)
    private val KEY_S = VirtualKey("s", "KeyS", 83)
    private val KEY_D = VirtualKey("d", "KeyD", 68)

    private val KEY_C = VirtualKey("c", "KeyC", 67)
    private val KEY_V = VirtualKey("v", "KeyV", 86)
    private val KEY_J = VirtualKey("j", "KeyJ", 74)
    private val KEY_K = VirtualKey("k", "KeyK", 75)
}
