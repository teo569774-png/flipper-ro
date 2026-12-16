package ro.flipper.app

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import com.google.zxing.integration.android.IntentIntegrator

class QrActivity : ToolActivity() {
    override val screenTitle = "Coduri QR"
    private lateinit var result: TextView
    private lateinit var img: ImageView
    private var last: String? = null

    override fun build() {
        section("Scanare")
        button("Scanează cu camera") {
            IntentIntegrator(this).apply {
                setPrompt("Încadrează codul în chenar")
                setBeepEnabled(true)
                setOrientationLocked(false)
            }.initiateScan()
        }
        result = text("—")
        val r = row()
        weighted(button("Copiază", r) {
            last?.let { (getSystemService(CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("QR", it)) }
        })
        weighted(button("Deschide link", r) {
            val l = last ?: return@button
            if (l.startsWith("http://") || l.startsWith("https://")) startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(l)))
            else result.text = "$l\n(conținutul nu este un link)"
        })

        section("Generare")
        val inp = input("Text, link, Wi-Fi (WIFI:T:WPA;S:nume;P:parolă;;)")
        button("Generează codul QR") { generate(inp.text.toString()) }
        img = ImageView(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(300), dp(300)).apply { setMargins(0, dp(8), 0, 0) }
        }
        root.addView(img)
    }

    private fun generate(t: String) {
        if (t.isEmpty()) return
        val m = QRCodeWriter().encode(t, BarcodeFormat.QR_CODE, 600, 600,
            mapOf(EncodeHintType.CHARACTER_SET to "UTF-8", EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M, EncodeHintType.MARGIN to 2))
        val px = IntArray(m.width * m.height) { i -> if (m.get(i % m.width, i / m.width)) 0xFF000000.toInt() else 0xFFFFFFFF.toInt() }
        img.setImageBitmap(Bitmap.createBitmap(px, m.width, m.height, Bitmap.Config.ARGB_8888))
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        val r = IntentIntegrator.parseActivityResult(requestCode, resultCode, data)
        if (r != null) {
            if (r.contents == null) result.text = "Scanare anulată."
            else { last = r.contents; result.text = "${r.formatName}:\n${r.contents}" }
        } else super.onActivityResult(requestCode, resultCode, data)
    }
}
