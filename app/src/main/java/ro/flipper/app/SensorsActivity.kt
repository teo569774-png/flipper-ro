package ro.flipper.app

import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.widget.TextView

class SensorsActivity : ToolActivity(), SensorEventListener {
    override val screenTitle = "Senzori"
    private val sm by lazy { getSystemService(SENSOR_SERVICE) as SensorManager }
    private val views = HashMap<Int, TextView>()
    private lateinit var compass: TextView
    private val rot = FloatArray(9); private val ori = FloatArray(3)
    private var grav: FloatArray? = null; private var mag: FloatArray? = null

    private val live = linkedMapOf(
        Sensor.TYPE_ACCELEROMETER to "Accelerometru (m/s²)",
        Sensor.TYPE_GYROSCOPE to "Giroscop (rad/s)",
        Sensor.TYPE_MAGNETIC_FIELD to "Câmp magnetic (µT)",
        Sensor.TYPE_LIGHT to "Lumină (lx)",
        Sensor.TYPE_PRESSURE to "Presiune (hPa)",
        Sensor.TYPE_PROXIMITY to "Proximitate (cm)",
        Sensor.TYPE_AMBIENT_TEMPERATURE to "Temperatură (°C)",
        Sensor.TYPE_RELATIVE_HUMIDITY to "Umiditate (%)",
        Sensor.TYPE_GRAVITY to "Gravitație (m/s²)",
        Sensor.TYPE_LINEAR_ACCELERATION to "Accelerație liniară (m/s²)",
        Sensor.TYPE_STEP_COUNTER to "Pași de la repornire",
    )

    override fun build() {
        section("Busolă")
        compass = text("Necesită accelerometru și magnetometru.", color = Ui.ORANGE, size = 22f)
        section("Valori în timp real")
        live.forEach { (type, label) ->
            val c = card()
            text(label, c, Ui.ORANGE)
            views[type] = text(if (sm.getDefaultSensor(type) == null) "indisponibil pe acest telefon" else "…", c,
                if (sm.getDefaultSensor(type) == null) Ui.MUTED else Ui.TEXT)
        }
        section("Toți senzorii (${sm.getSensorList(Sensor.TYPE_ALL).size})")
        sm.getSensorList(Sensor.TYPE_ALL).forEach { s ->
            note("${s.name} · ${s.vendor} · interval ${s.maximumRange} · rezoluție ${s.resolution} · ${s.power} mA", root)
        }
    }

    override fun onResume() {
        super.onResume()
        live.keys.forEach { t -> sm.getDefaultSensor(t)?.let { sm.registerListener(this, it, SensorManager.SENSOR_DELAY_UI) } }
    }

    override fun onPause() { super.onPause(); sm.unregisterListener(this) }

    override fun onSensorChanged(e: SensorEvent) {
        val t = e.sensor.type
        views[t]?.text = when (e.values.size) {
            1, 2 -> "%.2f".format(e.values[0])
            else -> "x %.2f   y %.2f   z %.2f".format(e.values[0], e.values[1], e.values[2])
        }
        if (t == Sensor.TYPE_ACCELEROMETER) grav = e.values.clone()
        if (t == Sensor.TYPE_MAGNETIC_FIELD) mag = e.values.clone()
        val g = grav; val m = mag
        if (g != null && m != null && SensorManager.getRotationMatrix(rot, null, g, m)) {
            SensorManager.getOrientation(rot, ori)
            val deg = ((Math.toDegrees(ori[0].toDouble()) + 360) % 360).toInt()
            val dirs = arrayOf("N", "NE", "E", "SE", "S", "SV", "V", "NV")
            compass.text = "$deg°  ${dirs[((deg + 22) / 45) % 8]}"
        }
    }

    override fun onAccuracyChanged(s: Sensor?, a: Int) {
        if (s?.type == Sensor.TYPE_MAGNETIC_FIELD && a <= SensorManager.SENSOR_STATUS_ACCURACY_LOW)
            note("Busola are precizie scăzută: mișcă telefonul în formă de 8 pentru calibrare.")
    }
}
