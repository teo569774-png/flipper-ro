package ro.flipper.app

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbManager
import android.os.Build
import android.text.InputType
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import com.hoho.android.usbserial.driver.UsbSerialPort
import com.hoho.android.usbserial.driver.UsbSerialProber
import kotlin.concurrent.thread

/**
 * Dispozitive USB și terminal serial real (CDC-ACM, FTDI, CH34x, CP210x, PL2303).
 * Servește și ca punte spre hardware extern pentru RFID, Sub-GHz și IR.
 */
class UsbActivity : ToolActivity() {
    override val screenTitle get() = when (intent.getStringExtra("mod")) {
        "rfid" -> "RFID 125 kHz"; "subghz" -> "Sub-GHz"; "ir" -> "IR extern"; else -> "USB"
    }
    private val usb by lazy { getSystemService(USB_SERVICE) as UsbManager }
    private lateinit var devices: LinearLayout
    private lateinit var term: TextView
    private lateinit var status: TextView
    private lateinit var baud: EditText
    private lateinit var cmd: EditText
    private var port: UsbSerialPort? = null
    @Volatile private var reading = false
    private val rx = StringBuilder()
    private val rfidBuf = ArrayList<Byte>()
    private val action by lazy { "$packageName.USB_PERMISSION" }

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) {
            if (i.action == action) refresh()
            if (i.action == UsbManager.ACTION_USB_DEVICE_DETACHED) { close(); refresh() }
            if (i.action == UsbManager.ACTION_USB_DEVICE_ATTACHED) refresh()
        }
    }

    override fun build() {
        val mode = intent.getStringExtra("mod")
        if (!packageManager.hasSystemFeature("android.hardware.usb.host")) {
            text("Telefonul nu suportă USB Host (OTG). Ai nevoie de un telefon cu OTG și un adaptor USB-C/micro-USB OTG.", color = Ui.RED)
        }
        when (mode) {
            "rfid" -> {
                note("Telefoanele nu au cititor RFID 125 kHz. Conectează prin OTG unul dintre aceste accesorii:")
                text("• Cititor RDM6300 / EM4100 cu adaptor USB-UART (9600 baud) — ID-ul cardului este decodat automat.\n• Flipper Zero prin USB (115200) — trimite comanda „rfid read”.\n• Cititoare USB tip tastatură (HID) — scriu ID-ul direct în câmpul de mai jos.")
            }
            "subghz" -> {
                note("Telefoanele nu au radio Sub-GHz (300–928 MHz). Conectează prin OTG:")
                text("• Flipper Zero prin USB — „subghz rx 433920000” pentru recepție, „subghz chat 433920000” pentru test.\n• Placă CC1101 + microcontroler cu firmware serial (ex: RfCat/firmware propriu) — afișez ce trimite.")
                note("Recepția este pasivă. Transmisia este permisă doar pe frecvențele legale din România (ex: 433,05–434,79 MHz, 868 MHz cu limite) și doar către dispozitivele tale.")
            }
            "ir" -> note("Emițător IR extern: Flipper Zero prin USB acceptă „ir tx NEC 0x04 0x08”.")
        }
        val r = row()
        weighted(button("Reîmprospătează", r) { refresh() })
        weighted(button("Deconectează", r) { close() })
        status = text("Niciun port deschis.")
        baud = input("Viteză (baud)", value = if (mode == "rfid") "9600" else "115200", type = InputType.TYPE_CLASS_NUMBER)
        section("Dispozitive USB")
        devices = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        root.addView(devices)

        section("Terminal serial")
        cmd = input("Comandă de trimis")
        val r2 = row()
        weighted(button("Trimite", r2) { send(cmd.text.toString()) })
        weighted(button("Golește", r2) { rx.clear(); term.text = "" })
        val presets = when (mode) {
            "rfid" -> listOf("rfid read", "rfid read normal", "rfid read indala")
            "subghz" -> listOf("subghz rx 433920000", "subghz rx 868350000", "subghz rx 315000000", "info device")
            "ir" -> listOf("ir tx NEC 0x04 0x08", "ir tx Samsung32 0x07 0x02", "ir universal tv Power")
            else -> listOf("help", "info device")
        }
        val r3 = row()
        presets.take(3).forEach { p -> weighted(button(p, r3) { cmd.setText(p); send(p) }) }
        val ctrl = row()
        weighted(button("Ctrl+C (oprește)", ctrl) { write(byteArrayOf(3)) })
        term = text("", card(), Ui.GREEN, 12f)

        val f = IntentFilter().apply { addAction(action); addAction(UsbManager.ACTION_USB_DEVICE_ATTACHED); addAction(UsbManager.ACTION_USB_DEVICE_DETACHED) }
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(receiver, f, RECEIVER_NOT_EXPORTED) else registerReceiver(receiver, f)
        refresh()
    }

    private fun refresh() {
        devices.removeAllViews()
        val list = usb.deviceList.values
        if (list.isEmpty()) { note("Niciun dispozitiv USB conectat. Folosește un adaptor OTG.", devices); return }
        val drivers = UsbSerialProber.getDefaultProber().findAllDrivers(usb).associateBy { it.device.deviceId }
        list.forEach { d -> deviceCard(d, drivers[d.deviceId] != null) }
    }

    private fun deviceCard(d: UsbDevice, serial: Boolean) {
        val c = card(devices)
        val perm = usb.hasPermission(d)
        text(if (perm) (d.productName ?: "Dispozitiv USB") else "Dispozitiv USB", c, Ui.ORANGE, 15f)
        text("VID:PID %04X:%04X · clasă %d · %d interfețe".format(d.vendorId, d.productId, d.deviceClass, d.interfaceCount), c)
        if (perm) {
            text("Producător: ${d.manufacturerName ?: "—"}", c)
            try { text("Serie: ${d.serialNumber ?: "—"}", c) } catch (_: SecurityException) {}
        }
        for (i in 0 until d.interfaceCount) {
            val itf = d.getInterface(i)
            note("Interfața $i: clasă ${itf.interfaceClass}/${itf.interfaceSubclass}, ${itf.endpointCount} endpoint-uri", c)
        }
        note(if (serial) "Port serial compatibil" else "Nu este un adaptor serial cunoscut", c)
        if (!perm) button("Cere permisiunea", c) { askPermission(d) }
        else if (serial) button("Deschide portul serial", c) { open(d) }
    }

    private fun askPermission(d: UsbDevice) {
        val flags = if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0
        val pi = PendingIntent.getBroadcast(this, 0, Intent(action).setPackage(packageName), flags)
        usb.requestPermission(d, pi)
    }

    private fun open(d: UsbDevice) {
        close()
        val drv = UsbSerialProber.getDefaultProber().probeDevice(d) ?: return
        try {
            val conn = usb.openDevice(d) ?: throw Exception("nu pot deschide dispozitivul")
            val p = drv.ports[0]
            p.open(conn)
            p.setParameters(baud.text.toString().toIntOrNull() ?: 115200, 8, UsbSerialPort.STOPBITS_1, UsbSerialPort.PARITY_NONE)
            try { p.dtr = true; p.rts = true } catch (_: Exception) {}
            port = p
            status.text = "Conectat: ${d.productName ?: drv.javaClass.simpleName} @ ${baud.text}"
            status.setTextColor(Ui.GREEN)
            readLoop(p)
        } catch (e: Exception) {
            status.text = "Eroare la deschidere: ${e.message}"; status.setTextColor(Ui.RED)
        }
    }

    private fun readLoop(p: UsbSerialPort) {
        reading = true
        thread {
            val buf = ByteArray(4096)
            while (reading) {
                val n = try { p.read(buf, 200) } catch (e: Exception) { ui { status.text = "Conexiune pierdută: ${e.message}" }; break }
                if (n > 0) onData(buf.copyOf(n))
            }
        }
    }

    private fun onData(b: ByteArray) {
        if (intent.getStringExtra("mod") == "rfid") parseRdm6300(b)
        val s = String(b, Charsets.UTF_8).replace("\r", "")
        ui {
            rx.append(s)
            if (rx.length > 20000) rx.delete(0, rx.length - 20000)
            term.text = rx
        }
    }

    /** Cadru RDM6300: 0x02, 10 caractere hex de date, 2 caractere hex checksum, 0x03. */
    private fun parseRdm6300(b: ByteArray) {
        for (x in b) {
            if (x.toInt() == 0x02) rfidBuf.clear()
            rfidBuf += x
            if (x.toInt() == 0x03 && rfidBuf.size == 14) {
                val ascii = String(rfidBuf.subList(1, 13).toByteArray(), Charsets.US_ASCII)
                val bytes = (0 until 6).mapNotNull { ascii.substring(it * 2, it * 2 + 2).toIntOrNull(16) }
                if (bytes.size == 6) {
                    val sum = bytes.take(5).fold(0) { a, v -> a xor v }
                    val ok = sum == bytes[5]
                    val card = ascii.substring(2, 10).toLong(16)
                    ui { rx.append("\n[RFID EM4100] ID ${ascii.substring(0, 10)} · nr. card %010d · %s\n".format(card, if (ok) "checksum corect" else "checksum GREȘIT")) }
                }
                rfidBuf.clear()
            }
        }
    }

    private fun send(t: String) {
        if (t.isEmpty()) return
        write((t + "\r\n").toByteArray())
    }

    private fun write(b: ByteArray) {
        val p = port ?: run { status.text = "Deschide mai întâi un port serial."; return }
        thread { try { p.write(b, 1000) } catch (e: Exception) { ui { status.text = "Eroare la trimitere: ${e.message}" } } }
    }

    private fun close() {
        reading = false
        try { port?.close() } catch (_: Exception) {}
        port = null
        if (::status.isInitialized) { status.text = "Niciun port deschis."; status.setTextColor(Ui.TEXT) }
    }

    override fun onDestroy() {
        close()
        try { unregisterReceiver(receiver) } catch (_: Exception) {}
        super.onDestroy()
    }
}
