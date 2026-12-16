package ro.flipper.app

import android.content.Context
import android.net.ConnectivityManager
import android.net.LinkProperties
import android.net.NetworkCapabilities
import java.net.Inet4Address

object NetUtil {
    fun link(ctx: Context): Pair<LinkProperties?, NetworkCapabilities?> {
        val cm = ctx.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val n = cm.activeNetwork ?: return null to null
        return cm.getLinkProperties(n) to cm.getNetworkCapabilities(n)
    }

    fun gateway(lp: LinkProperties?): String? =
        lp?.routes?.firstOrNull { it.isDefaultRoute && it.gateway is Inet4Address }?.gateway?.hostAddress
            ?: lp?.routes?.firstOrNull { it.isDefaultRoute }?.gateway?.hostAddress

    fun ipv4(lp: LinkProperties?) = lp?.linkAddresses?.firstOrNull { it.address is Inet4Address }

    fun timed(block: () -> Boolean): Pair<Boolean, Long> {
        val t = System.nanoTime()
        val ok = try { block() } catch (_: Exception) { false }
        return ok to (System.nanoTime() - t) / 1_000_000
    }
}
