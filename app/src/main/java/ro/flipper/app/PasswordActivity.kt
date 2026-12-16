package ro.flipper.app

import android.content.ClipData
import android.content.ClipboardManager
import android.widget.CheckBox
import android.widget.SeekBar
import android.widget.TextView
import java.security.SecureRandom
import kotlin.math.log2

class PasswordActivity : ToolActivity() {
    override val screenTitle = "Generator de parole"
    private val rnd = SecureRandom()
    private var length = 20
    private lateinit var out: TextView
    private lateinit var info: TextView
    private val boxes = LinkedHashMap<String, CheckBox>()

    override fun build() {
        val lenLabel = text("Lungime: $length")
        SeekBar(this).apply {
            max = 60; progress = length - 4
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, p: Int, u: Boolean) { length = p + 4; lenLabel.text = "Lungime: $length" }
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) { generate() }
            })
            root.addView(this)
        }
        mapOf("Litere mici" to "abcdefghijkmnopqrstuvwxyz", "Litere mari" to "ABCDEFGHJKLMNPQRSTUVWXYZ",
            "Cifre" to "23456789", "Simboluri" to "!@#\$%^&*()-_=+[]{};:,.?").forEach { (k, v) ->
            boxes[v] = CheckBox(this).apply { text = k; isChecked = true; setTextColor(Ui.TEXT); setOnCheckedChangeListener { _, _ -> generate() }; root.addView(this) }
        }
        note("Caracterele ușor de confundat (l, I, O, 0, 1) sunt excluse.")
        out = text("", card(), Ui.ORANGE, 20f)
        info = note("")
        val r = row()
        weighted(button("Generează", r) { generate() })
        weighted(button("Copiază", r) {
            (getSystemService(CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("parolă", out.text))
            info.text = info.text.toString() + "\nCopiată în clipboard."
        })
        generate()
    }

    private fun generate() {
        val sets = boxes.filter { it.value.isChecked }.keys.toList()
        if (sets.isEmpty()) { out.text = "Alege cel puțin un tip de caractere."; return }
        val all = sets.joinToString("")
        val chars = CharArray(length) { all[rnd.nextInt(all.length)] }
        // garantează cel puțin un caracter din fiecare categorie aleasă
        val pos = (0 until length).shuffled(rnd).take(sets.size.coerceAtMost(length))
        pos.forEachIndexed { i, p -> chars[p] = sets[i][rnd.nextInt(sets[i].length)] }
        out.text = String(chars)
        val bits = length * log2(all.length.toDouble())
        info.text = "Entropie ≈ %.0f biți · %s".format(bits, when { bits < 50 -> "slabă"; bits < 80 -> "bună"; bits < 110 -> "puternică"; else -> "foarte puternică" })
    }
}
