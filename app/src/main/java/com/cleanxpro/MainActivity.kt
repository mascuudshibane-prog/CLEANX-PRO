package com.cleanxpro

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.ImageView
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.documentfile.provider.DocumentFile
import java.util.zip.ZipInputStream

class MainActivity : Activity() {
    private lateinit var root: LinearLayout
    private lateinit var status: TextView
    private lateinit var list: LinearLayout
    private var selectedTree: DocumentFile? = null
    private val checkedFiles = linkedSetOf<Uri>()
    private val fileRows = linkedMapOf<Uri, CheckBox>()
    private val blue = Color.rgb(0, 190, 255)
    private val bg = Color.rgb(7, 11, 19)
    private val panel = Color.rgb(16, 25, 39)
    private val white = Color.WHITE

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildUi()
    }

    private fun buildUi() {
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(20, 26, 20, 16)
            setBackgroundColor(bg)
        }
        val logo = ImageView(this).apply {
            setImageResource(R.drawable.ic_cleanx_logo)
            contentDescription = "CLEANX PRO logo"
            scaleType = ImageView.ScaleType.FIT_CENTER
        }
        root.addView(logo, LinearLayout.LayoutParams(72, 72).apply { gravity = Gravity.CENTER_HORIZONTAL; bottomMargin = 8 })
        val title = TextView(this).apply {
            text = "CLEANX PRO"
            textSize = 27f
            setTextColor(blue)
            gravity = Gravity.CENTER
            typeface = android.graphics.Typeface.DEFAULT_BOLD
        }
        root.addView(title, matchWrap())
        val sub = TextView(this).apply {
            text = "SMART FILE MANAGER  •  STORAGE CLEANER"
            textSize = 10f
            setTextColor(Color.LTGRAY)
            gravity = Gravity.CENTER
            setPadding(0, 5, 0, 18)
        }
        root.addView(sub, matchWrap())

        root.addView(actionButton("SELECT FOLDER TO SCAN", true) { chooseFolder() }, matchWrap())
        root.addView(actionButton("EXTRACT ZIP ARCHIVE", false) { chooseZip() }, matchWrap())
        root.addView(actionButton("CLEAN SAFE TEMP FILES", false) { cleanSafeJunk() }, matchWrap())
        root.addView(actionButton("SELECT ALL VISIBLE FILES", false) { fileRows.values.forEach { it.isChecked = true } }, matchWrap())
        root.addView(actionButton("CLEAR SELECTION", false) { fileRows.values.forEach { it.isChecked = false } }, matchWrap())
        root.addView(actionButton("DELETE SELECTED FILES", false) { deleteSelected() }, matchWrap())

        status = TextView(this).apply {
            text = "Select a folder to begin. Your files stay on your device."
            textSize = 13f
            setTextColor(white)
            setPadding(4, 16, 4, 12)
        }
        root.addView(status, matchWrap())

        val scroll = ScrollView(this)
        list = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(8, 8, 8, 8)
            setBackgroundColor(panel)
        }
        scroll.addView(list)
        root.addView(scroll, LinearParams(1, 0))
        setContentView(root)
    }

    private fun matchWrap() = LinearParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
    private fun LinearParams(w: Int, h: Int) = LinearLayout.LayoutParams(w, h)

    private fun actionButton(label: String, primary: Boolean, action: () -> Unit) =
        Button(this).apply {
            text = label
            textSize = 12f
            isAllCaps = false
            setTextColor(if (primary) Color.BLACK else blue)
            setBackgroundColor(if (primary) blue else panel)
            setPadding(12, 10, 12, 10)
            setOnClickListener { action() }
            layoutParams = LinearParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = 8
            }
        }

    private fun chooseFolder() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT_TREE)
        try {
            startActivityForResult(intent, REQUEST_FOLDER)
        } catch (e: Exception) {
            toast("Folder picker is unavailable on this device.")
        }
    }

    private fun chooseZip() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
            putExtra(Intent.EXTRA_MIME_TYPES, arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream"))
        }
        try {
            startActivityForResult(intent, REQUEST_ZIP)
        } catch (e: Exception) {
            toast("File picker is unavailable on this device.")
        }
    }

    @Deprecated("Legacy activity result API used for broad Android compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != RESULT_OK) return
        val uri = data?.data ?: return
        when (requestCode) {
            REQUEST_FOLDER -> {
                try {
                    contentResolver.takePersistableUriPermission(
                        uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                    )
                    selectedTree = DocumentFile.fromTreeUri(this, uri)
                    scanFolder()
                } catch (e: Exception) {
                    toast("Could not access this folder. Please choose another folder.")
                }
            }
            REQUEST_ZIP -> extractZip(uri)
        }
    }

    private fun scanFolder() {
        val tree = selectedTree ?: return
        list.removeAllViews()
        fileRows.clear()
        checkedFiles.clear()
        val files = mutableListOf<DocumentFile>()
        collectFiles(tree, files)
        status.text = "Found ${files.size} files. Select items below to manage them."
        if (files.isEmpty()) addMessage("No files found in this folder.")
        files.take(500).forEach { file ->
            val cb = CheckBox(this).apply {
                text = "${file.name ?: "Unnamed file"}  •  ${formatSize(file.length())}"
                textSize = 12f
                setTextColor(white)
                buttonTintList = android.content.res.ColorStateList.valueOf(blue)
                setOnCheckedChangeListener { _, checked ->
                    if (checked) checkedFiles.add(file.uri) else checkedFiles.remove(file.uri)
                }
            }
            fileRows[file.uri] = cb
            list.addView(cb)
        }
        if (files.size > 500) addMessage("Showing first 500 files. The scan found ${files.size} total.")
    }

    private fun collectFiles(folder: DocumentFile, output: MutableList<DocumentFile>) {
        folder.listFiles().forEach { item ->
            if (item.isDirectory) collectFiles(item, output) else if (item.isFile) output.add(item)
        }
    }

    private fun deleteSelected() {
        val tree = selectedTree
        if (tree == null || checkedFiles.isEmpty()) {
            toast("Select a folder and at least one file first.")
            return
        }
        AlertDialog.Builder(this)
            .setTitle("Delete selected files?")
            .setMessage("This permanently deletes ${checkedFiles.size} selected items from the chosen folder.")
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Delete") { _, _ ->
                var deleted = 0
                checkedFiles.toList().forEach { uri ->
                    val doc = DocumentFile.fromSingleUri(this, uri)
                    if (doc?.delete() == true) deleted++
                }
                checkedFiles.clear()
                toast("Deleted $deleted files.")
                scanFolder()
            }.show()
    }

    private fun cleanSafeJunk() {
        val tree = selectedTree
        if (tree == null) {
            toast("Select a folder to scan first.")
            return
        }
        val files = mutableListOf<DocumentFile>()
        collectFiles(tree, files)
        val candidates = files.filter {
            val n = (it.name ?: "").lowercase()
            n.endsWith(".tmp") || n.endsWith(".temp") || n.endsWith(".cache")
        }
        if (candidates.isEmpty()) {
            toast("No recognized temporary files found.")
            return
        }
        AlertDialog.Builder(this)
            .setTitle("Review temporary files")
            .setMessage("Found ${candidates.size} files ending in .tmp, .temp, or .cache. These may still be in use. Delete only if you recognize them as safe to remove.")
            .setNegativeButton("Keep files", null)
            .setPositiveButton("Delete these files") { _, _ ->
                var deleted = 0
                candidates.forEach { if (it.delete()) deleted++ }
                toast("Removed $deleted temporary files.")
                scanFolder()
            }.show()
    }

    private fun extractZip(uri: Uri) {
        val tree = selectedTree
        if (tree == null) {
            toast("Select the destination folder first.")
            return
        }
        AlertDialog.Builder(this)
            .setTitle("Extract ZIP here?")
            .setMessage("Files will be extracted into a new folder. Existing files will not be overwritten.")
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Extract") { _, _ ->
                Thread {
                    try {
                        val name = "Extracted_${System.currentTimeMillis()}"
                        val destination = tree.createDirectory(name) ?: error("Cannot create destination folder")
                        var count = 0
                        contentResolver.openInputStream(uri).use { input ->
                            requireNotNull(input) { "Cannot read ZIP archive" }
                            ZipInputStream(input).use { zip ->
                                var entry = zip.nextEntry
                                val buffer = ByteArray(8192)
                                while (entry != null) {
                                    val cleanPath = entry.name.replace('\\', '/')
                                    val parts = cleanPath.split('/')
                                    require(parts.none { it == ".." || it.startsWith("/") }) { "Unsafe ZIP path" }
                                    var parent = destination
                                    for (part in parts.dropLast(1).filter { it.isNotBlank() }) {
                                        parent = parent.findFile(part) ?: parent.createDirectory(part)
                                        ?: error("Cannot create folder")
                                    }
                                    if (entry.isDirectory) {
                                        if (parts.lastOrNull().orEmpty().isNotBlank()) {
                                            parent.createDirectory(parts.last())
                                        }
                                    } else {
                                        val fileName = parts.lastOrNull().orEmpty()
                                        if (fileName.isNotBlank() && parent.findFile(fileName) == null) {
                                            val out = parent.createFile("application/octet-stream", fileName)
                                                ?: error("Cannot create file")
                                            contentResolver.openOutputStream(out.uri).use { output ->
                                                requireNotNull(output)
                                                var len = zip.read(buffer)
                                                while (len > 0) {
                                                    output.write(buffer, 0, len)
                                                    len = zip.read(buffer)
                                                }
                                            }
                                            count++
                                        }
                                    }
                                    zip.closeEntry()
                                    entry = zip.nextEntry
                                }
                            }
                        }
                        runOnUiThread {
                            toast("Extracted $count files into $name")
                            scanFolder()
                        }
                    } catch (e: Exception) {
                        runOnUiThread { toast("Extraction failed: ${e.message ?: "Invalid ZIP"}") }
                    }
                }.start()
            }.show()
    }

    private fun addMessage(message: String) {
        list.addView(TextView(this).apply {
            text = message
            setTextColor(Color.LTGRAY)
            textSize = 13f
            setPadding(8, 12, 8, 12)
        })
    }

    private fun formatSize(bytes: Long): String = when {
        bytes < 1024 -> "$bytes B"
        bytes < 1024 * 1024 -> "${bytes / 1024} KB"
        else -> String.format("%.1f MB", bytes / (1024f * 1024f))
    }

    private fun toast(message: String) = Toast.makeText(this, message, Toast.LENGTH_LONG).show()

    companion object {
        private const val REQUEST_FOLDER = 1001
        private const val REQUEST_ZIP = 1002
    }
}
