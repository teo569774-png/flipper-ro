package ro.flipper.app

import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.widget.TextView
import java.text.Normalizer
import kotlin.concurrent.thread
import kotlin.math.PI
import kotlin.math.sin

class MorseActivity : ToolActivity() {
    override val screenTitle = "Morse"
    private val code = mapOf(
        'A' to ".-", 'B' to "-...", 'C' to "-.-.", 'D' to "-..", 'E' to ".", 'F' to "..-.", 'G' to "--.", 'H' to "....",
        'I' to "..", 'J' to ".---", 'K' to "-.-", 'L' to ".-..", 'M' to "--", 'N' to "-.", 'O' to "---", 'P' to ".--.",
        'Q' to "--.-", 'R' to ".-.", 'S' to "...", 'T' to "-", 'U' to "..-", 'V' to "...-", 'W' to ".--", 'X' to "-..-",
        'Y' to "-.--", 'Z' to "--..", '0' to "-----", '1' to ".----", '2' to "..---", '3' to "...--", '4' to "....-",
        '5' to ".....", '6' to "-....", '7' to "--...", '8' to "---..", '9' to "----.", '.' to ".-.-.-", ',' to "--..--",
        '?' to "..--..", '!' to "-.-.--", '/' to "-..-.", '@' to ".--.-.", '=' to "-...-", '-' to "-....-", '(' to "-.--.", ')' to "-.--.-",
    )
    private val rev = code.entries.associate { (k, v) -> v to k }
    private lateinit var out: TextView
    @Volatile private var playing = false

    override fun build() {
        val inp = input("Text sau cod Morse (. - / spațiu)")
        val r = row()
        weighted(button("Text → Morse", r) { out.text = toMorse(inp.text.toString()) })
        weighted(button("Morse → Text", r) { out.text = fromMorse(inp.text.toString()) })
        out = text("—", card(), Ui.ORANGE, 18f)
        val speed = input("Viteză (cuvinte pe minut)", value = "15")
        val r2 = row()
        weighted(button("▶ Sunet", r2) { play(currentMorse(inp.text.toString()), speed.text.toString().toIntOrNull() ?: 15, false) })
        weighted(button("▶ Lanternă", r2) { play(currentMorse(inp.text.toString()), speed.text.toString().toIntOrNull() ?: 15, true) })
        weighted(button("■ Stop", r2) { playing = false })
        note("Diacriticele sunt convertite (ă→a, ș→s, ț→t, î/â→i/a).")
    }

    private fun currentMorse(t: String) = if (t.all { it in ".-/ " }) t else toMorse(t)

    private fun toMorse(t: String): String {
        val plain = Normalizer.normalize(t, Normalizer.Form.NFD).replace(Regex("\\p{M}"), "").uppercase()
        return plain.split(Regex("\\s+")).filter { it.isNotEmpty() }
            .joinToString(" / ") { w -> w.mapNotNull { code[it] }.joinToString(" ") }
    }

    private fun fromMorse(t: String) = t.trim().split(Regex("\\s*/\\s*")).joinToString(" ") { w ->
        w.split(Regex("\\s+")).filter { it.isNotEmpty() }.map { rev[it] ?: '?' }.joinToString("")
    }

    private fun play(morse: String, wpm: Int, torch: Boolean) {
        if (playing || morse.isBlank()) return
        playing = true
        val unit = (1200 / wpm.coerceIn(5, 40)).toLong()
        thread {
            val cam = getSystemService(CAMERA_SERVICE) as CameraManager
            val camId = if (torch) cam.cameraIdList.firstOrNull { cam.getCameraCharacteristics(it).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true } else null
            if (torch && camId == null) { ui { out.text = "Telefonul nu are bliț." }; playing = false; return@thread }
            val rate = 44100
            val track = if (!torch) AudioTrack.Builder()
                .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                .setAudioFormat(AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(rate).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                .setTransferMode(AudioTrack.MODE_STREAM).setBufferSizeInBytes(rate).build().also { it.play() } else null
            fun tone(ms: Long, on: Boolean) {
                if (torch) {
                    try { cam.setTorchMode(camId!!, on) } catch (_: Exception) {}
                    Thread.sleep(ms)
                } else {
                    val n = (rate * ms / 1000).toInt()
                    val buf = ShortArray(n) { i -> if (on) (sin(2 * PI * 700 * i / rate) * 12000 * (if (i < 200) i / 200.0 else if (i > n - 200) (n - i) / 200.0 else 1.0)).toInt().toShort() else 0 }
                    track!!.write(buf, 0, n)
                }
            }
            for (ch in morse) {
                if (!playing) break
                when (ch) {
                    '.' -> { tone(unit, true); tone(unit, false) }
                    '-' -> { tone(unit * 3, true); tone(unit, false) }
                    ' ' -> tone(unit * 2, false)
                    '/' -> tone(unit * 2, false)
                }
            }
            if (torch) try { cam.setTorchMode(camId!!, false) } catch (_: Exception) {}
            track?.let { Thread.sleep(300); it.stop(); it.release() }
            playing = false
        }
    }

    override fun onDestroy() { playing = false; super.onDestroy() }
}
