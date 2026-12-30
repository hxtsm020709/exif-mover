package local.exifcopier

import android.app.Activity
import android.app.AlertDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.util.Size
import android.view.View
import android.widget.Button
import android.widget.CheckBox
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {
    private var source: Uri? = null
    private var targets: List<Uri> = emptyList()
    private var snapshot: ExifSnapshot? = null
    private var metadata: List<MetadataEntry> = emptyList()
    private var busy = false
    private var pendingRenames: List<Pair<Uri, String>> = emptyList()

    private lateinit var sourceName: TextView
    private lateinit var sourceStatus: TextView
    private lateinit var metadataTitle: TextView
    private lateinit var metadataList: LinearLayout
    private lateinit var targetSummary: TextView
    private lateinit var result: TextView
    private lateinit var thumbnail: ImageView
    private lateinit var progress: ProgressBar
    private lateinit var renameFiles: CheckBox

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        sourceName = findViewById(R.id.sourceName)
        sourceStatus = findViewById(R.id.sourceStatus)
        metadataTitle = findViewById(R.id.metadataTitle)
        metadataList = findViewById(R.id.metadataList)
        targetSummary = findViewById(R.id.targetSummary)
        result = findViewById(R.id.result)
        thumbnail = findViewById(R.id.thumbnail)
        progress = findViewById(R.id.progress)
        renameFiles = findViewById(R.id.renameFiles)
        val root = findViewById<android.widget.ScrollView>(R.id.rootScroll)
        val header = findViewById<android.view.View>(R.id.header)
        SystemBars.apply(root, header, baseTop = header.paddingTop, baseBottom = root.paddingBottom)

        findViewById<Button>(R.id.pickSource).setOnClickListener { pickSource() }
        findViewById<Button>(R.id.pickTargets).setOnClickListener { pickTargets() }
        findViewById<Button>(R.id.copyExif).setOnClickListener { copySource() }
        findViewById<Button>(R.id.applyExif).setOnClickListener { confirmApply() }
        findViewById<Button>(R.id.copyText).setOnClickListener { copyMetadataText() }
        findViewById<Button>(R.id.editExif).setOnClickListener {
            source?.let {
                startActivityForResult(Intent(this, EditActivity::class.java).putExtra("uri", it.toString()), REQUEST_EDIT)
            }
        }
        updateButtons()
    }

    private fun pickSource() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "image/*"
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION or
                Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
        }
        startActivityForResult(intent, REQUEST_SOURCE)
    }

    private fun pickTargets() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "image/*"
            putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION or
                Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
        }
        startActivityForResult(intent, REQUEST_TARGETS)
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQUEST_MEDIA_WRITE) {
            val pending = pendingRenames
            pendingRenames = emptyList()
            if (resultCode == RESULT_OK) finishMediaRenames(pending)
            else appendResult("\n系统授权未通过：${pending.size} 张照片保留原文件名（EXIF 已写入）。")
            setBusy(false)
            return
        }
        if (resultCode != RESULT_OK || data == null) return
        when (requestCode) {
            REQUEST_SOURCE -> data.data?.let {
                persistPermission(it, data.flags)
                source = it
                snapshot = null
                targets = emptyList()
                metadata = emptyList()
                showResult(R.drawable.bg_result, R.color.text_secondary,
                    "写入前请备份重要照片。目标原有 EXIF 将被覆盖。")
                loadSource()
            }
            REQUEST_TARGETS -> {
                val selected = ArrayList<Uri>()
                data.clipData?.let { clip ->
                    for (i in 0 until clip.itemCount) selected += clip.getItemAt(i).uri
                }
                data.data?.let { selected += it }
                targets = selected.distinct()
                targets.forEach { persistPermission(it, data.flags) }
                updateTargetSummary()
                updateButtons()
            }
            REQUEST_EDIT -> loadSource()
        }
    }

    private fun persistPermission(uri: Uri, flags: Int) {
        try {
            val mode = flags and (Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
            if (mode != 0) contentResolver.takePersistableUriPermission(uri, mode)
        } catch (_: Exception) {
            // Immediate access is still available for providers that do not offer persistable grants.
        }
    }

    private fun loadSource() {
        val uri = source ?: return
        setBusy(true)
        sourceName.text = "正在读取…"
        setStatus(R.color.text_secondary, "正在解析全部元数据")
        metadataList.removeAllViews()
        Thread {
            try {
                val name = ExifRepository.displayName(contentResolver, uri)
                val rows = ExifRepository.readMetadata(contentResolver, uri)
                val attributes = try { ExifRepository.readAttributes(contentResolver, uri) } catch (_: Exception) { emptyMap() }
                val image = loadThumbnail(uri)
                runOnUiThread {
                    metadata = rows
                    sourceName.text = name
                    setStatus(R.color.text_secondary, "发现 ${rows.size} 项信息 · ${attributes.size} 个可编辑 EXIF 字段")
                    image?.let { thumbnail.setImageBitmap(it) }
                    renderMetadata()
                    setBusy(false)
                }
            } catch (e: Exception) {
                runOnUiThread {
                    sourceName.text = try { ExifRepository.displayName(contentResolver, uri) } catch (_: Exception) { "照片" }
                    setStatus(R.color.error, "读取失败：${e.message ?: e.javaClass.simpleName}")
                    metadataTitle.text = "源照片全部信息"
                    setBusy(false)
                }
            }
        }.start()
    }

    private fun loadThumbnail(uri: Uri): Bitmap? {
        if (Build.VERSION.SDK_INT < 29) return null
        return try { contentResolver.loadThumbnail(uri, Size(256, 256), null) } catch (_: Exception) { null }
    }

    private fun renderMetadata() {
        metadataTitle.text = "源照片全部信息（${metadata.size} 项）"
        metadataList.removeAllViews()
        var previousGroup = ""
        for (entry in metadata) {
            if (entry.group != previousGroup) {
                metadataList.addView(TextView(this).apply {
                    text = entry.group
                    setTextColor(getColor(R.color.primary))
                    textSize = 15f
                    setTypeface(typeface, android.graphics.Typeface.BOLD)
                    setPadding(0, if (previousGroup.isEmpty()) 2 else 22, 0, 6)
                })
                previousGroup = entry.group
            }
            metadataList.addView(TextView(this).apply {
                text = entry.name
                setTextColor(getColor(R.color.text_secondary))
                textSize = 12f
                setPadding(0, 6, 0, 0)
            })
            metadataList.addView(TextView(this).apply {
                text = entry.value.ifBlank { "（空）" }
                setTextColor(getColor(R.color.text_primary))
                textSize = 14f
                setTextIsSelectable(true)
                setPadding(0, 1, 0, 6)
            })
            metadataList.addView(View(this).apply {
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 1).apply {
                    topMargin = 5
                    bottomMargin = 5
                }
                setBackgroundColor(getColor(R.color.divider))
            })
        }
        if (metadata.isEmpty()) {
            metadataList.addView(TextView(this).apply { text = "没有读取到元数据" })
        }
    }

    private fun copySource() {
        val uri = source ?: return
        setBusy(true)
        setStatus(R.color.primary, "正在复制源照片信息…")
        Thread {
            try {
                val copied = ExifRepository.createSnapshot(this, uri)
                runOnUiThread {
                    snapshot = copied
                    val rawCount = copied.jpegSegments?.size ?: 0
                    setStatus(R.color.success,
                        "✓ 已复制：$rawCount 个原始元数据段，${copied.attributes.size} 个 EXIF 字段\n现在可以选择目标照片")
                    showResult(R.drawable.bg_success, R.color.success, "复制完成，源照片未修改。可继续批量选择目标照片。")
                    setBusy(false)
                    updateButtons()
                }
            } catch (e: Exception) {
                runOnUiThread {
                    setStatus(R.color.error, "复制失败：${e.message ?: e.javaClass.simpleName}")
                    setBusy(false)
                }
            }
        }.start()
    }

    private fun confirmApply() {
        val copied = snapshot ?: return
        if (targets.isEmpty()) return
        val shouldRename = renameFiles.isChecked
        val message = buildString {
            append("将用“${copied.sourceName}”的 EXIF 覆盖目标照片的原有信息，不修改画面。")
            if (shouldRename) {
                append("\n\n同时按源文件名改名，保留目标扩展名，重名自动加 (1)、(2)…")
            } else {
                append("\n\n不会修改目标文件名。")
            }
            append("\n\n此操作会直接写回原文件，请先备份重要照片。")
        }
        AlertDialog.Builder(this)
            .setTitle("写入 ${targets.size} 张目标照片？")
            .setMessage(message)
            .setNegativeButton("取消", null)
            .setPositiveButton("确认写入") { _, _ -> applyToTargets(copied, shouldRename) }
            .show()
    }

    private fun applyToTargets(copied: ExifSnapshot, shouldRename: Boolean) {
        setBusy(true)
        progress.visibility = View.VISIBLE
        progress.max = targets.size
        progress.progress = 0
        showResult(R.drawable.bg_result, R.color.text_secondary, "正在写入…")
        Thread {
            val successes = ArrayList<String>()
            val failures = ArrayList<String>()
            val pending = ArrayList<Pair<Uri, String>>()
            val taken = HashSet<String>()
            targets.forEachIndexed { index, uri ->
                val name = try { ExifRepository.displayName(contentResolver, uri) } catch (_: Exception) { "第 ${index + 1} 张" }
                var exifWritten = false
                try {
                    ExifRepository.applySnapshot(this, copied, uri)
                    exifWritten = true
                    if (!shouldRename) {
                        successes += name
                    } else {
                        taken.addAll(DocumentRenamer.siblingNames(contentResolver, uri))
                        taken.remove(name.lowercase())
                        when (val outcome = DocumentRenamer.rename(this, uri, copied.sourceName, name, taken)) {
                            is RenameResult.Done ->
                                successes += if (outcome.displayName == name) name else "$name → ${outcome.displayName}"
                            is RenameResult.NeedsSystemConsent -> {
                                pending += outcome.mediaUri to outcome.desiredName
                                successes += "$name → ${outcome.desiredName}（待系统确认）"
                            }
                            is RenameResult.Failed -> throw IllegalStateException(outcome.reason)
                        }
                    }
                } catch (e: Exception) {
                    val stage = if (exifWritten) "EXIF 已写入，但改名失败" else "写入失败"
                    failures += "$name：$stage（${e.message ?: e.javaClass.simpleName}）"
                }
                runOnUiThread {
                    progress.progress = index + 1
                    result.text = "正在写入 ${index + 1}/${targets.size}\n成功 ${successes.size}，失败 ${failures.size}"
                }
            }
            runOnUiThread {
                progress.visibility = View.GONE
                showResult(
                    if (failures.isEmpty()) R.drawable.bg_success else R.drawable.bg_error,
                    if (failures.isEmpty()) R.color.success else R.color.error,
                    buildString {
                        append("完成：成功 ${successes.size} 张，失败 ${failures.size} 张")
                        if (failures.isNotEmpty()) {
                            append("\n\n失败原因：\n")
                            append(failures.take(20).joinToString("\n"))
                        } else if (successes.isNotEmpty()) {
                            append("\n\n已写入：\n")
                            append(successes.take(20).joinToString("\n"))
                        }
                    }
                )
                if (pending.isNotEmpty()) {
                    appendResult("\n\n系统将询问是否允许改名，请点「允许」。")
                    requestMediaWrite(pending)
                } else {
                    setBusy(false)
                }
            }
        }.start()
    }

    private fun requestMediaWrite(pending: List<Pair<Uri, String>>) {
        if (Build.VERSION.SDK_INT < 30) {
            appendResult("\n${pending.size} 张照片需要 Android 11 以上才能改名。")
            setBusy(false)
            return
        }
        pendingRenames = pending
        try {
            val request = MediaStore.createWriteRequest(contentResolver, pending.map { it.first })
            startIntentSenderForResult(request.intentSender, REQUEST_MEDIA_WRITE, null, 0, 0, 0)
        } catch (e: Exception) {
            pendingRenames = emptyList()
            appendResult("\n无法请求改名授权：${e.message ?: e.javaClass.simpleName}")
            setBusy(false)
        }
    }

    private fun finishMediaRenames(pending: List<Pair<Uri, String>>) {
        var done = 0
        val failed = ArrayList<String>()
        for ((uri, desired) in pending) {
            try {
                if (DocumentRenamer.applyMediaRename(contentResolver, uri, desired)) done++ else failed += desired
            } catch (e: Exception) {
                failed += "$desired（${e.message ?: e.javaClass.simpleName}）"
            }
        }
        appendResult("\n\n系统授权后改名：成功 $done 张" + if (failed.isEmpty()) "" else "，失败：\n${failed.joinToString("\n")}")
    }

    private fun copyMetadataText() {
        if (metadata.isEmpty()) return
        val text = buildString {
            var group = ""
            for (entry in metadata) {
                if (group != entry.group) {
                    if (isNotEmpty()) append('\n')
                    append("[${entry.group}]\n")
                    group = entry.group
                }
                append(entry.name).append(": ").appendLine(entry.value)
            }
        }
        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("EXIF", text))
        Toast.makeText(this, "全部信息文本已复制", Toast.LENGTH_SHORT).show()
    }

    private fun setStatus(color: Int, text: String) {
        sourceStatus.setTextColor(getColor(color))
        sourceStatus.text = text
    }

    private fun showResult(background: Int, color: Int, text: CharSequence) {
        result.setBackgroundResource(background)
        result.setTextColor(getColor(color))
        result.text = text
    }

    private fun appendResult(text: String) {
        result.append(text)
    }

    private fun updateTargetSummary() {
        targetSummary.text = if (targets.isEmpty()) {
            if (snapshot == null) "请先复制源照片 EXIF" else "尚未选择目标照片"
        } else {
            val names = targets.map { try { ExifRepository.displayName(contentResolver, it) } catch (_: Exception) { "照片" } }
            "已选择 ${targets.size} 张：\n" + names.take(8).joinToString("、") +
                if (names.size > 8) " 等" else ""
        }
    }

    private fun setBusy(value: Boolean) {
        busy = value
        findViewById<Button>(R.id.pickSource).isEnabled = !busy
        renameFiles.isEnabled = !busy
        updateButtons()
    }

    private fun updateButtons() {
        findViewById<Button>(R.id.copyExif).isEnabled = source != null && !busy
        findViewById<Button>(R.id.editExif).isEnabled = source != null && !busy
        findViewById<Button>(R.id.copyText).isEnabled = metadata.isNotEmpty() && !busy
        findViewById<Button>(R.id.pickTargets).isEnabled = snapshot != null && !busy
        findViewById<Button>(R.id.applyExif).isEnabled = snapshot != null && targets.isNotEmpty() && !busy
        findViewById<Button>(R.id.copyExif).text = if (snapshot == null) "复制全部 EXIF" else "重新复制源照片 EXIF"
        updateTargetSummary()
    }

    companion object {
        private const val REQUEST_SOURCE = 1001
        private const val REQUEST_TARGETS = 1002
        private const val REQUEST_EDIT = 1003
        private const val REQUEST_MEDIA_WRITE = 1004
    }
}
