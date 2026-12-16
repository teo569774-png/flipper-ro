package ro.flipper.app

import android.app.PendingIntent
import android.content.Intent
import android.nfc.NdefMessage
import android.nfc.NdefRecord
import android.nfc.NfcAdapter
import android.nfc.Tag
import android.nfc.tech.IsoDep
import android.nfc.tech.MifareClassic
import android.nfc.tech.MifareUltralight
import android.nfc.tech.Ndef
import android.nfc.tech.NdefFormatable
import android.nfc.tech.NfcA
import android.nfc.tech.NfcV
import android.os.Build
import android.provider.Settings
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import java.nio.charset.Charset

class NfcActivity : ToolActivity() {
    override val screenTitle = "NFC"
    private var nfc: NfcAdapter? = null
    private lateinit var status: TextView
    private lateinit var result: LinearLayout
    private lateinit var writeInput: EditText
    private var pendingWrite: NdefMessage? = null

    override fun build() {
        nfc = NfcAdapter.getDefaultAdapter(this)
        if (nfc == null) {
            text("Acest telefon nu are cip NFC. Citirea tagurilor NFC necesită un telefon cu NFC; ca alternativă poți folosi un cititor extern USB (ex: ACR122U) în secțiunea USB.", color = Ui.RED)
            return
        }
        status = text("")
        button("Setări NFC") { startActivity(Intent(Settings.ACTION_NFC_SETTINGS)) }
        section("Scriere")
        writeInput = input("Text sau link (https://…) de scris pe tag")
        val r = row()
        weighted(button("Scrie la următorul tag", r) { armWrite() })
        weighted(button("Anulează", r) { pendingWrite = null; refreshStatus() })
        section("Rezultat")
        result = card()
        note("Apropie un tag de spatele telefonului.", result)
        refreshStatus()
    }

    private fun refreshStatus() {
        val a = nfc ?: return
        status.text = when {
            !a.isEnabled -> "NFC este oprit. Pornește-l din Setări."
            pendingWrite != null -> "Mod SCRIERE: apropie tagul pe care vrei să scrii."
            else -> "Mod CITIRE: apropie un tag NFC."
        }
        status.setTextColor(if (a.isEnabled) Ui.ORANGE else Ui.RED)
    }

    private fun armWrite() {
        val t = writeInput.text.toString()
        if (t.isBlank()) return
        val rec = if (t.startsWith("http://") || t.startsWith("https://") || t.startsWith("tel:") || t.startsWith("mailto:"))
            NdefRecord.createUri(t) else NdefRecord.createTextRecord("ro", t)
        pendingWrite = NdefMessage(arrayOf(rec))
        refreshStatus()
    }

    override fun onResume() {
        super.onResume()
        val a = nfc ?: return
        refreshStatus()
        val flags = if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0
        val pi = PendingIntent.getActivity(this, 0, Intent(this, javaClass).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP), flags)
        a.enableForegroundDispatch(this, pi, null, null)
    }

    override fun onPause() {
        super.onPause()
        nfc?.disableForegroundDispatch(this)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        val tag: Tag? = if (Build.VERSION.SDK_INT >= 33) intent.getParcelableExtra(NfcAdapter.EXTRA_TAG, Tag::class.java)
        else @Suppress("DEPRECATION") intent.getParcelableExtra(NfcAdapter.EXTRA_TAG)
        tag ?: return
        val msg = pendingWrite
        if (msg != null) write(tag, msg) else read(tag)
    }

    private fun write(tag: Tag, msg: NdefMessage) {
        result.removeAllViews()
        try {
            val ndef = Ndef.get(tag)
            if (ndef != null) {
                ndef.connect()
                if (!ndef.isWritable) throw Exception("tagul este protejat la scriere")
                if (ndef.maxSize < msg.toByteArray().size) throw Exception("mesajul are ${msg.toByteArray().size} B, tagul acceptă ${ndef.maxSize} B")
                ndef.writeNdefMessage(msg); ndef.close()
            } else {
                val f = NdefFormatable.get(tag) ?: throw Exception("tagul nu acceptă NDEF")
                f.connect(); f.format(msg); f.close()
            }
            text("✔ Scris cu succes pe tagul ${hex(tag.id)}", result, Ui.GREEN)
            pendingWrite = null
        } catch (e: Exception) {
            text("✘ Scrierea a eșuat: ${e.message}", result, Ui.RED)
        }
        refreshStatus()
    }

    private fun read(tag: Tag) {
        result.removeAllViews()
        text("UID: ${hex(tag.id)}", result, Ui.ORANGE, 16f)
        text("Tehnologii: " + tag.techList.joinToString { it.substringAfterLast('.') }, result)
        NfcA.get(tag)?.let { text("NFC-A · ATQA ${hex(it.atqa)} · SAK 0x%02X".format(it.sak), result) }
        NfcV.get(tag)?.let { text("NFC-V (ISO 15693) · DSFID 0x%02X".format(it.dsfId), result) }
        IsoDep.get(tag)?.let {
            text("ISO-DEP (ISO 14443-4)", result)
            it.historicalBytes?.let { h -> text("Octeți istorici: ${hex(h)}", result) }
            it.hiLayerResponse?.let { h -> text("Răspuns strat superior: ${hex(h)}", result) }
        }
        MifareClassic.get(tag)?.let { mc ->
            val type = when (mc.type) { MifareClassic.TYPE_CLASSIC -> "Classic"; MifareClassic.TYPE_PLUS -> "Plus"; MifareClassic.TYPE_PRO -> "Pro"; else -> "necunoscut" }
            text("MIFARE $type · ${mc.size} B · ${mc.sectorCount} sectoare · ${mc.blockCount} blocuri", result)
            try {
                mc.connect()
                var readable = 0
                for (s in 0 until mc.sectorCount) {
                    if (mc.authenticateSectorWithKeyA(s, MifareClassic.KEY_DEFAULT) ||
                        mc.authenticateSectorWithKeyA(s, MifareClassic.KEY_NFC_FORUM) ||
                        mc.authenticateSectorWithKeyA(s, MifareClassic.KEY_MIFARE_APPLICATION_DIRECTORY)) {
                        readable++
                        val first = mc.sectorToBlock(s)
                        for (b in first until first + mc.getBlockCountInSector(s)) note("Bloc $b: ${hex(mc.readBlock(b))}", result)
                    }
                }
                text("Sectoare citite cu cheile publice standard: $readable/${mc.sectorCount}", result)
                mc.close()
            } catch (e: Exception) { note("Citire MIFARE: ${e.message}", result) }
        } ?: run {
            if (tag.techList.any { it.endsWith("MifareClassic") }.not() && NfcA.get(tag)?.sak?.toInt()?.let { it == 0x08 || it == 0x18 } == true)
                note("Tagul pare MIFARE Classic, dar cipul NFC al acestui telefon nu suportă MIFARE Classic.", result)
        }
        MifareUltralight.get(tag)?.let { mu ->
            try {
                mu.connect()
                text("MIFARE Ultralight / NTAG", result)
                for (p in 0 until 16 step 4) note("Pagini $p-${p + 3}: ${hex(mu.readPages(p))}", result)
                mu.close()
            } catch (e: Exception) { note("Citire pagini: ${e.message}", result) }
        }
        Ndef.get(tag)?.let { nd ->
            try {
                nd.connect()
                text("NDEF · ${nd.type} · max ${nd.maxSize} B · ${if (nd.isWritable) "se poate scrie" else "doar citire"}", result)
                val m = nd.ndefMessage ?: nd.cachedNdefMessage
                if (m == null) note("Tagul nu conține mesaje NDEF.", result)
                m?.records?.forEachIndexed { i, r -> text("Înregistrarea ${i + 1}: ${describe(r)}", result) }
                nd.close()
            } catch (e: Exception) { note("NDEF: ${e.message}", result) }
        } ?: note("Tagul nu este formatat NDEF.", result)
    }

    private fun describe(r: NdefRecord): String {
        r.toUri()?.let { return "Link: $it" }
        if (r.tnf == NdefRecord.TNF_WELL_KNOWN && r.type.contentEquals(NdefRecord.RTD_TEXT)) {
            val p = r.payload
            val utf16 = (p[0].toInt() and 0x80) != 0
            val langLen = p[0].toInt() and 0x3F
            val lang = String(p, 1, langLen, Charsets.US_ASCII)
            val txt = String(p, 1 + langLen, p.size - 1 - langLen, if (utf16) Charsets.UTF_16 else Charsets.UTF_8)
            return "Text [$lang]: $txt"
        }
        if (r.tnf == NdefRecord.TNF_MIME_MEDIA) return "MIME ${String(r.type, Charset.forName("US-ASCII"))}: ${r.payload.size} B"
        return "TNF ${r.tnf}, tip ${hex(r.type)}, ${r.payload.size} B"
    }
}
