package ro.flipper.app

import android.content.Intent
import android.net.Uri
import android.text.format.DateFormat
import android.text.format.Formatter
import android.widget.LinearLayout
import android.widget.TextView
import androidx.documentfile.provider.DocumentFile

class FilesActivity : ToolActivity() {
    override val screenTitle = "Explorator de fișiere"
    private lateinit var list: LinearLayout
    private lateinit var path: TextView
    private val stack = ArrayList<DocumentFile>()

    override fun build() {
        note("Aplicația vede doar folderele pe care le alegi tu. Permisiunea se păstrează până o revoci.")
        val r = row()
        weighted(button("Alege un folder", r) {
            startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT_TREE), 7)
        })
        weighted(button("⬆ Înapoi", r) { if (stack.size > 1) { stack.removeAt(stack.size - 1); show() } })
        path = text("", color = Ui.ORANGE)
        list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        root.addView(list)
        contentResolver.persistedUriPermissions.firstOrNull()?.let { p ->
            DocumentFile.fromTreeUri(this, p.uri)?.let { stack.add(it); show() }
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        val uri: Uri = data?.data ?: return
        if (requestCode != 7 || resultCode != RESULT_OK) return
        contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        stack.clear()
        DocumentFile.fromTreeUri(this, uri)?.let { stack.add(it); show() }
    }

    private fun show() {
        list.removeAllViews()
        val dir = stack.last()
        path.text = "/" + stack.joinToString("/") { it.name ?: "?" }
        val items = dir.listFiles().sortedWith(compareBy({ !it.isDirectory }, { it.name?.lowercase() }))
        if (items.isEmpty()) note("Folder gol.", list)
        text("${items.count { it.isDirectory }} foldere · ${items.count { it.isFile }} fișiere", list, Ui.MUTED, 12f)
        items.forEach { f ->
            val c = card(list)
            text((if (f.isDirectory) "📁 " else "📄 ") + (f.name ?: "?"), c, if (f.isDirectory) Ui.ORANGE else Ui.TEXT)
            val date = DateFormat.format("dd.MM.yyyy HH:mm", f.lastModified())
            if (f.isFile) note("${Formatter.formatFileSize(this, f.length())} · ${f.type ?: "tip necunoscut"} · $date", c) else note("$date", c)
            c.setOnClickListener {
                if (f.isDirectory) { stack.add(f); show() }
                else try {
                    startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(f.uri, f.type ?: "*/*").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
                } catch (_: Exception) { path.text = "Nicio aplicație nu poate deschide acest fișier." }
            }
            if (f.isFile) c.setOnLongClickListener {
                val share = Intent(Intent.ACTION_SEND).setType(f.type ?: "*/*").putExtra(Intent.EXTRA_STREAM, f.uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                startActivity(Intent.createChooser(share, "Trimite fișierul")); true
            }
        }
        note("Atinge pentru a deschide · ține apăsat pentru a trimite.", list)
    }
}
