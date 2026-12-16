package ro.flipper.app

import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.ConsumerIrManager

class MainActivity : ToolActivity() {
    override val screenTitle = "Flipper RO"

    override fun build() {
        note("Instrument hardware pentru Android. Folosește funcțiile radio, NFC, IR și de rețea doar pe dispozitive și sisteme pe care le deții sau pentru care ai autorizare.")
        val pm = packageManager
        val ir = (getSystemService(CONSUMER_IR_SERVICE) as? ConsumerIrManager)?.hasIrEmitter() == true

        fun tool(name: String, desc: String, available: Boolean?, cls: Class<*>, extra: String? = null) {
            val c = card()
            val status = when (available) {
                true -> "● disponibil"
                false -> "○ lipsă hardware"
                null -> "◐ necesită accesoriu"
            }
            text("$name   $status", c, if (available == false) Ui.RED else Ui.ORANGE, 16f)
            note(desc, c)
            button("Deschide", c) {
                startActivity(Intent(this, cls).apply { if (extra != null) putExtra("mod", extra) })
            }
        }

        tool("Bluetooth BLE", "Scanare dispozitive apropiate, semnal RSSI, conectare GATT.",
            pm.hasSystemFeature(PackageManager.FEATURE_BLUETOOTH_LE), BluetoothActivity::class.java)
        tool("Wi-Fi", "Rețeaua conectată, IP, gateway, DNS și diagnosticare.",
            pm.hasSystemFeature(PackageManager.FEATURE_WIFI), WifiActivity::class.java)
        tool("NFC", "Citire taguri, tehnologii, date NDEF și scriere.",
            pm.hasSystemFeature(PackageManager.FEATURE_NFC), NfcActivity::class.java)
        tool("Infraroșu", "Telecomandă TV (NEC, Samsung, Sony) și coduri brute pentru aer condiționat.",
            ir, IrActivity::class.java)
        tool("RFID 125 kHz", "Citire prin cititor extern USB (RDM6300/USB-UART) sau Flipper Zero conectat prin USB.",
            null, UsbActivity::class.java, "rfid")
        tool("Sub-GHz", "Recepție și analiză prin hardware extern pe USB (Flipper Zero, CC1101 cu firmware serial).",
            null, UsbActivity::class.java, "subghz")
        tool("USB", "Dispozitive USB conectate, informații hardware și terminal serial.",
            pm.hasSystemFeature(PackageManager.FEATURE_USB_HOST), UsbActivity::class.java)
        tool("Senzori", "Accelerometru, giroscop, busolă și toți senzorii disponibili.",
            true, SensorsActivity::class.java)
        tool("Rețea", "Ping, DNS, test porturi și scanarea dispozitivelor din rețeaua ta.",
            true, NetworkActivity::class.java)
        tool("Coduri QR", "Scanare cu camera și generare.",
            pm.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY), QrActivity::class.java)
        tool("Morse", "Traducere text ⇄ Morse, redare audio și cu lanterna.", true, MorseActivity::class.java)
        tool("Generator de parole", "Parole aleatorii generate local cu SecureRandom.", true, PasswordActivity::class.java)
        tool("Explorator de fișiere", "Fișierele din folderele pe care le aprobi.", true, FilesActivity::class.java)
    }
}
