package ro.flipper.app

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Intent
import android.os.Build
import android.widget.LinearLayout
import android.widget.TextView

@SuppressLint("MissingPermission")
class BluetoothActivity : ToolActivity() {
    override val screenTitle = "Bluetooth BLE"
    private val adapter: BluetoothAdapter? by lazy { (getSystemService(BLUETOOTH_SERVICE) as BluetoothManager).adapter }
    private val found = LinkedHashMap<String, ScanResult>()
    private lateinit var list: LinearLayout
    private lateinit var status: TextView
    private lateinit var gattLog: TextView
    private var scanning = false
    private var gatt: BluetoothGatt? = null
    private var lastRender = 0L

    private val perms: Array<String>
        get() = if (Build.VERSION.SDK_INT >= 31)
            arrayOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
        else arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)

    override fun build() {
        if (adapter == null) {
            text("Acest telefon nu are Bluetooth. Pentru scanare BLE ai nevoie de un telefon cu Bluetooth Low Energy.", color = Ui.RED)
            return
        }
        status = text("Stare: oprit")
        val r = row()
        weighted(button("Pornește scanarea", r) { startScan() })
        weighted(button("Oprește", r) { stopScan() })
        section("Conexiune GATT")
        gattLog = note("Apasă pe un dispozitiv din listă pentru a te conecta și a vedea serviciile lui.")
        section("Dispozitive găsite")
        list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        root.addView(list)
    }

    private fun startScan() {
        withPermissions(perms) { ok ->
            if (!ok) { status.text = "Permisiunea Bluetooth a fost refuzată."; return@withPermissions }
            val a = adapter ?: return@withPermissions
            if (!a.isEnabled) {
                status.text = "Bluetooth este oprit. Pornește-l și încearcă din nou."
                startActivity(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
                return@withPermissions
            }
            val scanner = a.bluetoothLeScanner ?: run { status.text = "Scannerul BLE nu este disponibil."; return@withPermissions }
            found.clear(); list.removeAllViews()
            val settings = ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build()
            scanner.startScan(null, settings, callback)
            scanning = true
            status.text = "Stare: scanez… (se oprește automat după 30 s)"
            main.postDelayed({ stopScan() }, 30_000)
        }
    }

    private fun stopScan() {
        if (!scanning) return
        try { adapter?.bluetoothLeScanner?.stopScan(callback) } catch (_: Exception) {}
        scanning = false
        status.text = "Stare: oprit · ${found.size} dispozitive găsite"
        render()
    }

    private val callback = object : ScanCallback() {
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            found[result.device.address] = result
            val now = System.currentTimeMillis()
            if (now - lastRender > 800) { lastRender = now; ui { render() } }
        }
        override fun onScanFailed(errorCode: Int) {
            ui { status.text = "Scanarea a eșuat (cod $errorCode)." }
        }
    }

    private fun render() {
        list.removeAllViews()
        found.values.sortedByDescending { it.rssi }.forEach { res ->
            val c = card(list)
            val name = res.scanRecord?.deviceName ?: try { res.device.name } catch (_: Exception) { null } ?: "(fără nume)"
            text(name, c, Ui.ORANGE, 15f)
            text("Adresă: ${res.device.address}", c)
            text("Semnal: ${res.rssi} dBm  ${bars(res.rssi)}", c)
            val tx = res.scanRecord?.txPowerLevel
            if (tx != null && tx != Int.MIN_VALUE) text("Putere TX anunțată: $tx dBm", c)
            val uuids = res.scanRecord?.serviceUuids
            if (!uuids.isNullOrEmpty()) note("Servicii anunțate: ${uuids.joinToString()}", c)
            val mfg = res.scanRecord?.manufacturerSpecificData
            if (mfg != null && mfg.size() > 0) note("ID producător: 0x%04X".format(mfg.keyAt(0)), c)
            if (Build.VERSION.SDK_INT >= 26) note(if (res.isConnectable) "Se poate conecta" else "Doar anunț (nu acceptă conexiune)", c)
            c.setOnClickListener { connect(res) }
        }
    }

    private fun bars(rssi: Int) = when {
        rssi > -55 -> "▮▮▮▮"; rssi > -67 -> "▮▮▮▯"; rssi > -80 -> "▮▮▯▯"; else -> "▮▯▯▯"
    }

    private fun connect(res: ScanResult) {
        stopScan()
        gatt?.close()
        gattLog.text = "Mă conectez la ${res.device.address}…"
        gatt = res.device.connectGatt(this, false, object : BluetoothGattCallback() {
            override fun onConnectionStateChange(g: BluetoothGatt, st: Int, newState: Int) {
                if (newState == BluetoothProfile.STATE_CONNECTED) {
                    ui { gattLog.text = "Conectat. Caut serviciile…" }
                    g.discoverServices()
                } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                    ui { gattLog.text = "Deconectat (cod $st)." }
                    g.close()
                }
            }
            override fun onServicesDiscovered(g: BluetoothGatt, st: Int) {
                val sb = StringBuilder("Conectat la ${g.device.address}\n")
                g.services.forEach { s ->
                    sb.append("Serviciu ${s.uuid}\n")
                    s.characteristics.forEach { ch -> sb.append("  └ caracteristică ${ch.uuid} (proprietăți 0x%02X)\n".format(ch.properties)) }
                }
                if (g.services.isEmpty()) sb.append("Dispozitivul nu a raportat servicii.")
                ui { gattLog.text = sb.toString() }
            }
        })
    }

    override fun onDestroy() {
        stopScan()
        try { gatt?.close() } catch (_: Exception) {}
        super.onDestroy()
    }
}
