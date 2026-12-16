package ro.flipper.app

import android.content.Intent
import android.hardware.ConsumerIrManager
import android.widget.LinearLayout
import android.widget.TextView

/** Telecomandă IR reală prin ConsumerIrManager. Codurile sunt generate după protocoalele standard. */
class IrActivity : ToolActivity() {
    override val screenTitle = "Infraroșu"
    private var ir: ConsumerIrManager? = null
    private lateinit var status: TextView

    override fun build() {
        ir = getSystemService(CONSUMER_IR_SERVICE) as? ConsumerIrManager
        if (ir?.hasIrEmitter() != true) {
            text("Acest telefon nu are emițător infraroșu (blaster IR).", color = Ui.RED)
            note("Telefoane cu IR: multe modele Xiaomi/Redmi/POCO, unele Huawei/Honor și Samsung mai vechi. Alternativă: un emițător IR extern prin USB-serial (ex: Flipper Zero cu comanda „ir tx”) din secțiunea USB.")
            button("Deschide USB / serial") { startActivity(Intent(this, UsbActivity::class.java).putExtra("mod", "ir")) }
            return
        }
        status = text("Emițător IR detectat.", color = Ui.GREEN)
        ir?.carrierFrequencies?.let { r -> note("Frecvențe suportate: " + r.joinToString { "${it.minFrequency / 1000}-${it.maxFrequency / 1000} kHz" }) }

        remote("Samsung TV", listOf("Pornire" to 0x02, "Vol +" to 0x07, "Vol −" to 0x0B, "Mut" to 0x0F, "Canal +" to 0x12, "Canal −" to 0x10, "Sursă" to 0x01, "Meniu" to 0x1A, "OK" to 0x68, "Sus" to 0x60, "Jos" to 0x61, "Stânga" to 0x65, "Dreapta" to 0x62, "Înapoi" to 0x58)) {
            send(38000, Ir.samsung(0x07, it))
        }
        remote("LG TV", listOf("Pornire" to 0x08, "Vol +" to 0x02, "Vol −" to 0x03, "Mut" to 0x09, "Canal +" to 0x00, "Canal −" to 0x01, "Sursă" to 0x0B, "OK" to 0x44, "Sus" to 0x40, "Jos" to 0x41, "Stânga" to 0x07, "Dreapta" to 0x06, "Înapoi" to 0x28)) {
            send(38000, Ir.nec(0x04, it))
        }
        remote("Sony TV", listOf("Pornire" to 21, "Vol +" to 18, "Vol −" to 19, "Mut" to 20, "Canal +" to 16, "Canal −" to 17, "Sursă" to 37)) {
            send(40000, Ir.sony12(1, it))
        }
        remote("Philips TV (RC5)", listOf("Pornire" to 12, "Vol +" to 16, "Vol −" to 17, "Mut" to 13, "Canal +" to 32, "Canal −" to 33)) {
            send(36000, Ir.rc5(0, it))
        }

        section("Cod NEC personalizat")
        val addr = input("Adresă hex (ex: 04)")
        val cmd = input("Comandă hex (ex: 08)")
        button("Trimite NEC") {
            val a = addr.text.toString().toIntOrNull(16); val c = cmd.text.toString().toIntOrNull(16)
            if (a == null || c == null) status.text = "Adresă sau comandă invalidă." else send(38000, Ir.nec(a, c))
        }

        section("Aer condiționat / cod brut")
        note("Aparatele de aer condiționat trimit toată starea (mod, temperatură, ventilator) într-un singur cod lung, diferit la fiecare marcă și model. Lipește codul brut al aparatului tău (de ex. din fișierele .ir Flipper „type: raw” sau din baza IRDB): frecvența și duratele în microsecunde.")
        val freq = input("Frecvență Hz (ex: 38000)", value = "38000")
        val raw = input("Durate µs separate prin spațiu sau virgulă (ex: 9000 4500 560 560 …)")
        button("Trimite codul brut") {
            val f = freq.text.toString().toIntOrNull() ?: 38000
            val p = raw.text.toString().split(Regex("[,\\s]+")).mapNotNull { it.trim().removePrefix("-").toIntOrNull() }
            if (p.size < 2) status.text = "Codul brut trebuie să aibă cel puțin două durate." else send(f, p.toIntArray())
        }
    }

    private fun remote(name: String, keys: List<Pair<String, Int>>, fire: (Int) -> Unit) {
        section(name)
        val c = card()
        var r: LinearLayout? = null
        keys.forEachIndexed { i, (label, code) ->
            if (i % 3 == 0) r = row(c)
            weighted(button(label, r!!) { fire(code); status.text = "Trimis: $name · $label" })
        }
    }

    private fun send(freq: Int, pattern: IntArray) {
        try { ir?.transmit(freq, pattern) } catch (e: Exception) { status.text = "Eroare IR: ${e.message}" }
    }
}

object Ir {
    private fun pulses(header: IntArray, bits: List<Boolean>, one: IntArray, zero: IntArray, tail: IntArray): IntArray {
        val out = ArrayList<Int>()
        header.forEach { out += it }
        bits.forEach { b -> (if (b) one else zero).forEach { out += it } }
        tail.forEach { out += it }
        return out.toIntArray()
    }
    private fun lsb(v: Int, n: Int) = (0 until n).map { (v shr it) and 1 == 1 }

    fun nec(addr: Int, cmd: Int): IntArray {
        val bits = lsb(addr, 8) + lsb(addr.inv() and 0xFF, 8) + lsb(cmd, 8) + lsb(cmd.inv() and 0xFF, 8)
        return pulses(intArrayOf(9000, 4500), bits, intArrayOf(560, 1690), intArrayOf(560, 560), intArrayOf(560, 40000))
    }

    fun samsung(addr: Int, cmd: Int): IntArray {
        val bits = lsb(addr, 8) + lsb(addr, 8) + lsb(cmd, 8) + lsb(cmd.inv() and 0xFF, 8)
        return pulses(intArrayOf(4500, 4500), bits, intArrayOf(560, 1690), intArrayOf(560, 560), intArrayOf(560, 40000))
    }

    /** Sony SIRC 12 biți, trimis de 3 ori (cerință a protocolului). */
    fun sony12(addr: Int, cmd: Int): IntArray {
        val bits = lsb(cmd, 7) + lsb(addr, 5)
        val frame = ArrayList<Int>()
        frame += 2400; frame += 600
        bits.forEach { frame += if (it) 1200 else 600; frame += 600 }
        val dur = frame.sum()
        frame[frame.size - 1] = 600 + (45000 - dur).coerceAtLeast(600)
        return (frame + frame + frame).toIntArray()
    }

    /** Philips RC5: codare Manchester, bit 889 µs. */
    fun rc5(addr: Int, cmd: Int): IntArray {
        val bits = listOf(true, true, false) + (4 downTo 0).map { (addr shr it) and 1 == 1 } + (5 downTo 0).map { (cmd shr it) and 1 == 1 }
        val halves = ArrayList<Boolean>() // true = puls (purtătoare pornită)
        bits.forEach { b -> if (b) { halves += false; halves += true } else { halves += true; halves += false } }
        while (halves.isNotEmpty() && !halves[0]) halves.removeAt(0)
        val out = ArrayList<Int>()
        var cur = halves[0]; var len = 0
        halves.forEach { h -> if (h == cur) len += 889 else { out += len; cur = h; len = 889 } }
        out += len
        if (out.size % 2 == 0) out[out.size - 1] = 90000 else out += 90000
        return out.toIntArray()
    }
}
