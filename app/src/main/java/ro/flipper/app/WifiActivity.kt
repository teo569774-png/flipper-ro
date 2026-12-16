package ro.flipper.app

import android.Manifest
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import android.widget.LinearLayout
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.URL
import kotlin.concurrent.thread

class WifiActivity : ToolActivity() {
    override val screenTitle = "Wi-Fi"
    private lateinit var info: LinearLayout
    private lateinit var diag: LinearLayout

    override fun build() {
        note("Numele rețelei (SSID) este afișat doar dacă acorzi permisiunea de locație și locația este pornită — este o regulă Android.")
        button("Actualizează informațiile") { load() }
        info = card()
        section("Diagnosticare")
        button("Rulează diagnosticarea") { runDiag() }
        diag = card()
        withPermissions(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)) { load() }
    }

    @Suppress("DEPRECATION")
    private fun load() {
        info.removeAllViews()
        val (lp, caps) = NetUtil.link(this)
        if (lp == null || caps == null) { text("Nu ești conectat la nicio rețea.", info, Ui.RED); return }
        val onWifi = caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
        text("Tip conexiune: " + when {
            onWifi -> "Wi-Fi"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "date mobile"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
            else -> "altul"
        }, info, Ui.ORANGE)
        if (onWifi) {
            val wm = applicationContext.getSystemService(WIFI_SERVICE) as WifiManager
            val wi = wm.connectionInfo
            text("SSID: ${wi.ssid?.trim('"') ?: "—"}", info)
            text("BSSID: ${wi.bssid ?: "—"}", info)
            text("Semnal: ${wi.rssi} dBm (nivel ${WifiManager.calculateSignalLevel(wi.rssi, 5)}/4)", info)
            text("Viteză legătură: ${wi.linkSpeed} Mbps", info)
            text("Frecvență: ${wi.frequency} MHz (${if (wi.frequency > 4900) "5/6 GHz" else "2,4 GHz"})", info)
        }
        lp.linkAddresses.forEach { text("IP: ${it.address.hostAddress}/${it.prefixLength}", info) }
        text("Gateway: ${NetUtil.gateway(lp) ?: "—"}", info)
        lp.dnsServers.forEach { text("DNS: ${it.hostAddress}", info) }
        text("Interfață: ${lp.interfaceName ?: "—"}", info)
        text("Internet validat: ${if (caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)) "da" else "nu"}", info)
        text("Lățime de bandă estimată: ↓${caps.linkDownstreamBandwidthKbps / 1000} Mbps ↑${caps.linkUpstreamBandwidthKbps / 1000} Mbps", info)
    }

    private fun line(ok: Boolean, t: String) = ui { text((if (ok) "✔ " else "✘ ") + t, diag, if (ok) Ui.GREEN else Ui.RED) }

    private fun runDiag() {
        diag.removeAllViews()
        text("Rulez testele…", diag, Ui.MUTED)
        thread {
            val (lp, _) = NetUtil.link(this)
            val gw = NetUtil.gateway(lp)
            if (gw != null) {
                val (ok, ms) = NetUtil.timed { InetAddress.getByName(gw).isReachable(1500) }
                line(ok, "Gateway $gw " + if (ok) "răspunde ($ms ms)" else "nu răspunde la ping (unele routere blochează ICMP)")
            } else line(false, "Nu există gateway implicit")
            lp?.dnsServers?.forEach { d ->
                val (ok, ms) = NetUtil.timed { InetAddress.getByName(d.hostAddress).isReachable(1500) }
                line(ok, "Server DNS ${d.hostAddress} " + if (ok) "accesibil ($ms ms)" else "nu răspunde la ping")
            }
            var resolved = ""
            val (dnsOk, dnsMs) = NetUtil.timed { resolved = InetAddress.getByName("google.com").hostAddress ?: ""; resolved.isNotEmpty() }
            line(dnsOk, if (dnsOk) "Rezolvare DNS google.com → $resolved ($dnsMs ms)" else "Rezolvarea DNS a eșuat")
            var code = 0
            val (httpOk, httpMs) = NetUtil.timed {
                val c = URL("https://connectivitycheck.gstatic.com/generate_204").openConnection() as HttpURLConnection
                c.connectTimeout = 4000; c.readTimeout = 4000
                code = c.responseCode; c.disconnect(); code == 204
            }
            line(httpOk, if (httpOk) "Acces la internet HTTPS ($httpMs ms)" else "Testul HTTPS a eșuat (cod $code) — posibil portal captiv sau fără internet")
            ui { text("Gata.", diag, Ui.MUTED) }
        }
    }
}
