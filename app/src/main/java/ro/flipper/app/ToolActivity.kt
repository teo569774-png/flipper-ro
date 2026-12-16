package ro.flipper.app

import android.app.Activity
import android.content.pm.PackageManager
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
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

/** Culori și elemente comune pentru interfața neagră cu portocaliu. */
object Ui {
    const val ORANGE = 0xFFFF8200.toInt()
    const val ORANGE_DARK = 0xFF7A3E00.toInt()
    const val BG = 0xFF0B0B0B.toInt()
    const val CARD = 0xFF181818.toInt()
    const val TEXT = 0xFFFFE0C0.toInt()
    const val MUTED = 0xFFB08A60.toInt()
    const val RED = 0xFFFF5050.toInt()
    const val GREEN = 0xFF60E070.toInt()
}

abstract class ToolActivity : Activity() {
    protected lateinit var root: LinearLayout
    protected val main = Handler(Looper.getMainLooper())
    private var permCallback: ((Boolean) -> Unit)? = null

    abstract val screenTitle: String

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val scroll = ScrollView(this).apply { setBackgroundColor(Ui.BG); isFillViewport = true }
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(16), dp(16), dp(32))
        }
        scroll.addView(root)
        setContentView(scroll)
        header(screenTitle)
        build()
    }

    abstract fun build()

    fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    fun header(t: String) = TextView(this).apply {
        text = t.uppercase()
        setTextColor(Ui.ORANGE)
        textSize = 24f
        typeface = Typeface.MONOSPACE
        setTypeface(typeface, Typeface.BOLD)
        setPadding(0, 0, 0, dp(12))
        root.addView(this)
    }

    fun section(t: String, parent: LinearLayout = root) = TextView(this).apply {
        text = "▌ $t"
        setTextColor(Ui.ORANGE)
        textSize = 16f
        typeface = Typeface.MONOSPACE
        setPadding(0, dp(14), 0, dp(6))
        parent.addView(this)
    }

    fun text(t: String, parent: LinearLayout = root, color: Int = Ui.TEXT, size: Float = 14f) = TextView(this).apply {
        text = t
        setTextColor(color)
        textSize = size
        typeface = Typeface.MONOSPACE
        setTextIsSelectable(true)
        setPadding(0, dp(2), 0, dp(2))
        parent.addView(this)
    }

    fun note(t: String, parent: LinearLayout = root) = text(t, parent, Ui.MUTED, 12f)

    fun card(parent: LinearLayout = root): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(12), dp(10), dp(12), dp(10))
        background = GradientDrawable().apply {
            setColor(Ui.CARD); cornerRadius = dp(10).toFloat(); setStroke(dp(1), Ui.ORANGE_DARK)
        }
        val lp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        lp.setMargins(0, dp(4), 0, dp(4))
        layoutParams = lp
        parent.addView(this)
    }

    fun button(label: String, parent: LinearLayout = root, onClick: () -> Unit): Button = Button(this).apply {
        text = label
        isAllCaps = false
        setTextColor(0xFF000000.toInt())
        typeface = Typeface.MONOSPACE
        setTypeface(typeface, Typeface.BOLD)
        background = GradientDrawable().apply { setColor(Ui.ORANGE); cornerRadius = dp(8).toFloat() }
        val lp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(48))
        lp.setMargins(0, dp(4), 0, dp(4))
        layoutParams = lp
        setOnClickListener { onClick() }
        parent.addView(this)
    }

    fun input(hint: String, parent: LinearLayout = root, value: String = "", type: Int = InputType.TYPE_CLASS_TEXT): EditText =
        EditText(this).apply {
            this.hint = hint
            setText(value)
            inputType = type
            setTextColor(Ui.TEXT)
            setHintTextColor(Ui.MUTED)
            typeface = Typeface.MONOSPACE
            background = GradientDrawable().apply {
                setColor(0xFF111111.toInt()); cornerRadius = dp(8).toFloat(); setStroke(dp(1), Ui.ORANGE)
            }
            setPadding(dp(10), dp(10), dp(10), dp(10))
            val lp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
            lp.setMargins(0, dp(4), 0, dp(4))
            layoutParams = lp
            parent.addView(this)
        }

    fun row(parent: LinearLayout = root): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        parent.addView(this)
    }

    fun weighted(v: View) {
        v.layoutParams = LinearLayout.LayoutParams(0, dp(48), 1f).apply { setMargins(dp(2), dp(4), dp(2), dp(4)) }
    }

    fun ui(block: () -> Unit) = main.post(block)

    /** Cere permisiunile lipsă și apelează callback cu true dacă toate au fost acordate. */
    fun withPermissions(perms: Array<String>, cb: (Boolean) -> Unit) {
        val missing = perms.filter { checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }
        if (missing.isEmpty()) { cb(true); return }
        permCallback = cb
        requestPermissions(missing.toTypedArray(), 4242)
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 4242) {
            val ok = grantResults.isNotEmpty() && grantResults.all { it == PackageManager.PERMISSION_GRANTED }
            permCallback?.invoke(ok)
            permCallback = null
        }
    }

    fun hex(bytes: ByteArray?): String = bytes?.joinToString(":") { "%02X".format(it) } ?: "—"
}
