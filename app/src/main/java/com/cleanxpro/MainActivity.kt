package com.cleanxpro

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.*
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.documentfile.provider.DocumentFile
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

class MainActivity : Activity() {
    private val bg = Color.rgb(8, 13, 23)
    private val panel = Color.rgb(18, 27, 43)
    private val accent = Color.rgb(0, 210, 230)
    private val muted = Color.rgb(155, 171, 190)
    private val white = Color.WHITE
    private lateinit var root: LinearLayout
    private lateinit var list: LinearLayout
    private lateinit var status: TextView
    private lateinit var countText: TextView
    private lateinit var search: EditText
    private var selectedTree: DocumentFile? = null
    private val files = mutableListOf<DocumentFile>()
    private val selected = linkedMapOf<Uri, DocumentFile>()
    private val checks = linkedMapOf<Uri, CheckBox>()
    private val channelId = "cleanx_activity"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        createNotificationChannel()
        buildScreen()
        askNotificationPermission()
    }

    private fun buildScreen() {
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(18, 18, 18, 12)
            setBackgroundColor(bg)
        }
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val mark = TextView(this).apply {
            text = "CX"
            textSize = 23f
            gravity = Gravity.CENTER
            setTextColor(Color.BLACK)
            setBackgroundColor(accent)
            typeface = android.graphics.Typeface.DEFAULT_BOLD
        }
        header.addView(mark, LinearLayout.LayoutParams(54, 54))
        val brand = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(12, 0, 0, 0) }
        brand.addView(TextView(this).apply {
            text = "CLEANX PRO"
            textSize = 22f
            typeface = android.graphics.Typeface.DEFAULT_BOLD
            setTextColor(white)
        })
        brand.addView(TextView(this).apply {
            text = "FILE MANAGER  •  ZIP TOOLS"
            textSize = 10f
            setTextColor(muted)
        })
        header.addView(brand, LinearLayout.LayoutParams(0, -2, 1f))
        header.addView(TextView(this).apply {
            text = "● READY"
            textSize = 10f
            setTextColor(accent)
        })
        root.addView(header)
        root.addView(space(16))

        root.addView(button("＋  Choose storage folder", true) { chooseFolder() })
        root.addView(space(8))
        root.addView(button("＋  Open ZIP archive", false) { chooseZip() })
        root.addView(space(12))

        val stats = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(14, 12, 14, 12)
            setBackgroundColor(panel)
        }
        stats.addView(TextView(this).apply {
            text = "YOUR STORAGE"
            textSize = 10f
            setTextColor(muted)
        })
        countText = TextView(this).apply {
            text = "No folder selected"
            textSize = 18f
            typeface = android.graphics.Typeface.DEFAULT_BOLD
            setTextColor(white)
            setPadding(0, 5, 0, 0)
        }
        stats.addView(countText)
        root.addView(stats)
        root.addView(space(10))

        search = EditText(this).apply {
            hint = "Search files by name..."
            textSize = 14f
            isSingleLine = true
            setTextColor(white)
            setHintTextColor(muted)
            setPadding(14, 4, 14, 4)
            setBackgroundColor(panel)
            addTextChangedListener(SimpleWatcher { renderFiles() })
        }
        root.addView(search, LinearLayout.LayoutParams(-1, 48))
        root.addView(space(8))

        val tools = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        tools.addView(smallButton("Select all") { selectAll() }, LinearLayout.LayoutParams(0, 44, 1f))
        tools.addView(smallButton("Clear") { clearSelection() }, LinearLayout.LayoutParams(0, 44, 1f).apply { leftMargin = 7 })
        tools.addView(smallButton("ZIP selected") { createZip() }, LinearLayout.LayoutParams(0, 44, 1f).apply { leftMargin = 7 })
        root.addView(tools)
        root.addView(space(7))

        val actions = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        actions.addView(smallButton("Share") { shareSelected() }, LinearLayout.LayoutParams(0, 42, 1f))
        actions.addView(smallButton("Delete") { deleteSelected() }, LinearLayout.LayoutParams(0, 42, 1f).apply { leftMargin = 7 })
        actions.addView(smallButton("Refresh") { scanFolder() }, LinearLayout.LayoutParams(0, 42, 1f).apply { leftMargin = 7 })
        root.addView(actions)
        root.addView(space(8))

        status = TextView(this).apply {
            text = "Choose a folder. CLEANX PRO only accesses locations you grant."
            textSize = 12f
            setTextColor(muted)
            setPadding(2, 4, 2, 8)
        }
        root.addView(status)

        val scroll = ScrollView(this)
        list = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, 4, 0, 12)
        }
        scroll.addView(list)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)
    }

    private class SimpleWatcher(val changed: () -> Unit) : android.text.TextWatcher {
        override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
        override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) { changed() }
        override fun afterTextChanged(s: android.text.Editable?) {}
    }

    private fun space(height: Int) = View(this).apply {
        layoutParams = LinearLayout.LayoutParams(1, height)
    }

    private fun button(label: String, primary: Boolean, action: () -> Unit) = Button(this).apply {
        text = label
        isAllCaps = false
        textSize = 14f
        setTextColor(if (primary) Color.BLACK else accent)
        setBackgroundColor(if (primary) accent else panel)
        setOnClickListener { action() }
        minHeight = 48
    }

    private fun smallButton(label: String, action: () -> Unit) = Button(this).apply {
        text = label
        isAllCaps = false
        textSize = 11f
        setTextColor(accent)
        setBackgroundColor(panel)
        setOnClickListener { action() }
        minHeight = 40
    }

    private fun chooseFolder() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT_TREE)
        startActivityForResult(intent, REQUEST_FOLDER)
    }

    private fun chooseZip() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "application/zip"
        }
        startActivityForResult(intent, REQUEST_ZIP)
    }

    @Deprecated("Uses activity result API for compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != RESULT_OK) return
        val uri = data?.data ?: return
        when (requestCode) {
            REQUEST_FOLDER -> try {
                val flags = data.flags and (Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
                contentResolver.takePersistableUriPermission(uri, flags)
                selectedTree = DocumentFile.fromTreeUri(this, uri)
                scanFolder()
            } catch (e: Exception) {
                toast("Folder access failed: ${e.message}")
            }
            REQUEST_ZIP -> extractZip(uri)
            REQUEST_CREATE_ZIP -> writeZip(uri)
        }
    }

    private fun scanFolder() {
        val folder = selectedTree ?: run { toast("Choose a folder first."); return }
        files.clear()
        selected.clear()
        checks.clear()
        try {
            collectFiles(folder, "", files, 0)
            countText.text = "${files.size} files found"
            status.text = "Folder: ${folder.name ?: "Selected storage"}"
            renderFiles()
            notifyUser("Scan complete", "${files.size} files found in selected folder.")
        } catch (e: Exception) {
            status.text = "Could not read this folder. Check the folder permission."
            toast("Scan failed: ${e.message}")
        }
    }

    private fun collectFiles(folder: DocumentFile, prefix: String, output: MutableList<DocumentFile>, depth: Int) {
        if (depth > 12 || output.size >= 3000) return
        folder.listFiles().forEach { item ->
            val name = item.name ?: "Unnamed"
            if (item.isDirectory) collectFiles(item, "$prefix$name/", output, depth + 1)
            else if (item.isFile) output.add(item)
        }
    }

    private fun renderFiles() {
        if (!::list.isInitialized) return
        list.removeAllViews()
        checks.clear()
        val query = if (::search.isInitialized) search.text.toString().trim().lowercase() else ""
        val visible = files.filter { (it.name ?: "").lowercase().contains(query) }
        if (visible.isEmpty()) {
            list.addView(TextView(this).apply {
                text = if (files.isEmpty()) "No files yet. Choose a folder to scan." else "No matching files."
                setTextColor(muted)
                gravity = Gravity.CENTER
                setPadding(10, 30, 10, 30)
            })
        }
        visible.forEach { file ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(8, 5, 8, 5)
                setBackgroundColor(panel)
            }
            val cb = CheckBox(this).apply {
                buttonTintList = android.content.res.ColorStateList.valueOf(accent)
                isChecked = selected.containsKey(file.uri)
                setOnCheckedChangeListener { _, checked ->
                    if (checked) selected[file.uri] = file else selected.remove(file.uri)
                    status.text = "${selected.size} selected"
                }
            }
            checks[file.uri] = cb
            row.addView(cb)
            val details = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            details.addView(TextView(this).apply {
                text = file.name ?: "Unnamed file"
                textSize = 13f
                setTextColor(white)
                maxLines = 2
            })
            details.addView(TextView(this).apply {
                text = "${formatSize(file.length())}  •  ${file.typeLabel()}"
                textSize = 10f
                setTextColor(muted)
            })
            row.addView(details, LinearLayout.LayoutParams(0, -2, 1f))
            row.setOnClickListener { openFile(file) }
            list.addView(row, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 5 })
        }
        status.text = "${visible.size} shown  •  ${selected.size} selected"
    }

    private fun DocumentFile.typeLabel(): String {
        val ext = name?.substringAfterLast('.', "")?.uppercase().orEmpty()
        return if (ext.isBlank()) "FILE" else ext.take(8)
    }

    private fun selectAll() {
        val query = search.text.toString().trim().lowercase()
        files.filter { (it.name ?: "").lowercase().contains(query) }.forEach { selected[it.uri] = it }
        renderFiles()
    }

    private fun clearSelection() {
        selected.clear()
        renderFiles()
    }

    private fun openFile(file: DocumentFile) {
        try {
            val mime = contentResolver.getType(file.uri) ?: "*/*"
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(file.uri, mime)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            startActivity(Intent.createChooser(intent, "Open with"))
        } catch (e: Exception) {
            toast("No app found to open this file.")
        }
    }

    private fun shareSelected() {
        if (selected.isEmpty()) { toast("Select files first."); return }
        val uris = ArrayList(selected.keys)
        val intent = if (uris.size == 1) Intent(Intent.ACTION_SEND).apply {
            type = contentResolver.getType(uris[0]) ?: "*/*"
            putExtra(Intent.EXTRA_STREAM, uris[0])
        } else Intent(Intent.ACTION_SEND_MULTIPLE).apply {
            type = "*/*"
            putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
        }
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        startActivity(Intent.createChooser(intent, "Share selected files"))
    }

    private fun deleteSelected() {
        if (selected.isEmpty()) { toast("Select files first."); return }
        AlertDialog.Builder(this)
            .setTitle("Delete selected files?")
            .setMessage("Delete ${selected.size} selected files? This cannot be undone.")
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Delete") { _, _ ->
                var removed = 0
                selected.values.toList().forEach { if (it.delete()) removed++ }
                selected.clear()
                scanFolder()
                notifyUser("Delete finished", "$removed files deleted.")
                toast("$removed files deleted.")
            }.show()
    }

    private fun createZip() {
        if (selected.isEmpty()) { toast("Select files to ZIP first."); return }
        val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "application/zip"
            putExtra(Intent.EXTRA_TITLE, "CLEANX_Selected_Files.zip")
        }
        startActivityForResult(intent, REQUEST_CREATE_ZIP)
    }

    private fun writeZip(destination: Uri) {
        val snapshot = selected.values.toList()
        Thread {
            try {
                contentResolver.openOutputStream(destination).use { raw ->
                    requireNotNull(raw) { "Cannot create ZIP file" }
                    ZipOutputStream(raw).use { zip ->
                        val usedNames = hashSetOf<String>()
                        snapshot.forEach { file ->
                            var name = file.name ?: "file"
                            var candidate = name
                            var index = 1
                            while (!usedNames.add(candidate)) {
                                candidate = "${name.substringBeforeLast('.', name)}_${index}." + name.substringAfterLast('.', "")
                                index++
                            }
                            zip.putNextEntry(ZipEntry(candidate))
                            contentResolver.openInputStream(file.uri).use { input ->
                                requireNotNull(input) { "Cannot read $name" }
                                input.copyTo(zip)
                            }
                            zip.closeEntry()
                        }
                    }
                }
                runOnUiThread {
                    notifyUser("ZIP created", "${snapshot.size} files added to your archive.")
                    toast("ZIP created successfully.")
                }
            } catch (e: Exception) {
                runOnUiThread { toast("ZIP failed: ${e.message}") }
            }
        }.start()
    }

    private fun extractZip(uri: Uri) {
        val folder = selectedTree ?: run { toast("Choose destination folder first."); return }
        AlertDialog.Builder(this)
            .setTitle("Extract ZIP archive")
            .setMessage("Files will be extracted into a new folder. Unsafe paths are blocked. Existing files will not be overwritten.")
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Extract") { _, _ ->
                Thread {
                    try {
                        val destination = folder.createDirectory("CLEANX_Extracted_${System.currentTimeMillis()}")
                            ?: error("Cannot create destination folder")
                        var extracted = 0
                        var totalBytes = 0L
                        contentResolver.openInputStream(uri).use { raw ->
                            requireNotNull(raw) { "Cannot open ZIP" }
                            ZipInputStream(raw).use { zip ->
                                val buffer = ByteArray(8192)
                                var entry = zip.nextEntry
                                while (entry != null) {
                                    val path = entry.name.replace('\\', '/')
                                    require(!path.startsWith("/") && path.split('/').none { it == ".." }) { "Unsafe ZIP path blocked" }
                                    val segments = path.split('/').filter { it.isNotBlank() }
                                    if (segments.isNotEmpty()) {
                                        var parent = destination
                                        for (segment in segments.dropLast(1)) {
                                            parent = parent.findFile(segment) ?: parent.createDirectory(segment)
                                                ?: error("Cannot create directory")
                                        }
                                        val last = segments.last()
                                        if (entry.isDirectory) {
                                            if (parent.findFile(last) == null) parent.createDirectory(last)
                                        } else if (parent.findFile(last) == null) {
                                            val outFile = parent.createFile("application/octet-stream", last)
                                                ?: error("Cannot create file")
                                            contentResolver.openOutputStream(outFile.uri).use { output ->
                                                requireNotNull(output)
                                                var n = zip.read(buffer)
                                                while (n > 0) {
                                                    totalBytes += n
                                                    require(totalBytes <= MAX_EXTRACT_BYTES) { "Archive exceeds 500 MB safety limit" }
                                                    output.write(buffer, 0, n)
                                                    n = zip.read(buffer)
                                                }
                                            }
                                            extracted++
                                        }
                                    }
                                    zip.closeEntry()
                                    entry = zip.nextEntry
                                }
                            }
                        }
                        runOnUiThread {
                            scanFolder()
                            notifyUser("ZIP extraction complete", "$extracted files extracted.")
                            toast("$extracted files extracted.")
                        }
                    } catch (e: Exception) {
                        runOnUiThread { toast("Extraction failed: ${e.message ?: "Invalid ZIP"}") }
                    }
                }.start()
            }.show()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(channelId, "CLEANX PRO activity", NotificationManager.IMPORTANCE_DEFAULT)
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun askNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), REQUEST_NOTIFICATIONS)
        }
    }

    private fun notifyUser(title: String, message: String) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        val notification = NotificationCompat.Builder(this, channelId)
            .setSmallIcon(R.drawable.ic_cleanx_logo)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .build()
        getSystemService(NotificationManager::class.java).notify((System.currentTimeMillis() % Int.MAX_VALUE).toInt(), notification)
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
        private const val REQUEST_CREATE_ZIP = 1003
        private const val REQUEST_NOTIFICATIONS = 1004
        private const val MAX_EXTRACT_BYTES = 500L * 1024L * 1024L
    }
}
