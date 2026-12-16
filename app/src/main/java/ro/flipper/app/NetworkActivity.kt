package ro.flipper.app

import android.text.InputType
import android.widget.LinearLayout
import android.widget.TextView
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.thread

class NetworkActivity : ToolActivity() {
    override val screenTitle = "Rețea"
    private lateinit var out: LinearLayout
    private lateinit var scanStatus: TextView
    private lateinit var hosts: LinearLayout
    @Volatile private var scanning = false

    override fun build() {
        section("Ping și porturi")
        val host = input("Adresă sau nume (ex: 192.168.1.1)", value = NetUtil.gateway(NetUtil.link(this).first) ?: "")
        val port = input("Port (ex: 80)", value = "80", type = InputType.TYPE_CLASS_NUMBER)
        val r = row()
        weighted(button("Ping", r) { ping(host.text.toString().trim()) })
        weighted(button("Test port", r) { tcp(host.text.toString().trim(), port.text.toString().toIntOrNull() ?: 80) })
        weighted(button("DNS", r) { dns(host.text.toString().trim()) })
        out = card()

        section("Scanare rețea locală")
        note("Scanează doar rețeaua ta sau una pentru care ai permisiunea administratorului. Se verifică adresele din subrețeaua /24 curentă.")
        val r2 = row()
        weighted(button("Scanează", r2) { scan() })
        weighted(button("Oprește", r2) { scanning = false })
        scanStatus = text("—")
        hosts = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        root.addView(hosts)
    }

    private fun log(t: String, ok: Boolean? = null) = ui {
        text(t, out, when (ok) { true -> Ui.GREEN; false -> Ui.RED; null -> Ui.TEXT })
    }

    private fun ping(h: String) {
        if (h.isEmpty()) return
        thread {
            repeat(4) { i ->
                val (ok, ms) = NetUtil.timed { InetAddress.getByName(h).isReachable(2000) }
                log("Ping ${i + 1} → $h: " + if (ok) "$ms ms" else "fără răspuns", ok)
            }
        }
    }

    private fun tcp(h: String, p: Int) {
        if (h.isEmpty()) return
        thread {
            val (ok, ms) = NetUtil.timed { Socket().use { it.connect(InetSocketAddress(h, p), 2500) }; true }
            log("Port $p pe $h: " + if (ok) "DESCHIS ($ms ms)" else "închis sau filtrat", ok)
        }
    }

    private fun dns(h: String) {
        if (h.isEmpty()) return
        thread {
            try {
                InetAddress.getAllByName(h).forEach { log("$h → ${it.hostAddress}", true) }
                val rev = InetAddress.getByName(h).canonicalHostName
                log("Nume invers: $rev")
            } catch (e: Exception) { log("DNS eșuat: ${e.message}", false) }
        }
    }

    private fun scan() {
        if (scanning) return
        val la = NetUtil.ipv4(NetUtil.link(this).first)
        if (la == null) { scanStatus.text = "Nu am găsit o adresă IPv4 locală. Conectează-te la Wi-Fi."; return }
        val b = (la.address as Inet4Address).address
        val prefix = "${b[0].toInt() and 255}.${b[1].toInt() and 255}.${b[2].toInt() and 255}."
        hosts.removeAllViews()
        scanning = true
        val done = AtomicInteger(0); val alive = AtomicInteger(0)
        val ports = intArrayOf(80, 443, 22, 445, 139, 554, 8080, 62078)
        scanStatus.text = "Scanez ${prefix}1-254…"
        thread {
            val pool = Executors.newFixedThreadPool(48)
            for (i in 1..254) pool.execute {
                if (!scanning) return@execute
                val ip = prefix + i
                try {
                    val addr = InetAddress.getByName(ip)
                    var up = addr.isReachable(400)
                    val open = mutableListOf<Int>()
                    for (p in ports) {
                        if (!scanning) break
                        try { Socket().use { it.connect(InetSocketAddress(addr, p), 250) }; open += p; up = true } catch (_: Exception) {}
                    }
                    if (up) {
                        alive.incrementAndGet()
                        val name = addr.canonicalHostName.takeIf { it != ip }
                        val me = ip == la.address.hostAddress
                        ui {
                            val c = card(hosts)
                            text(ip + (if (me) "  (acest telefon)" else ""), c, Ui.ORANGE)
                            if (name != null) text("Nume: $name", c)
                            text("Porturi deschise: " + if (open.isEmpty()) "niciunul din cele testate" else open.joinToString(), c)
                        }
                    }
                } catch (_: Exception) {}
                val d = done.incrementAndGet()
                if (d % 10 == 0 || d == 254) ui { scanStatus.text = "Progres $d/254 · active: ${alive.get()}" }
            }
            pool.shutdown(); pool.awaitTermination(5, TimeUnit.MINUTES)
            scanning = false
            ui { scanStatus.text = "Scanare terminată · ${alive.get()} dispozitive au răspuns. Unele dispozitive blochează ping-ul și nu apar." }
        }
    }

    override fun onDestroy() { scanning = false; super.onDestroy() }
}
