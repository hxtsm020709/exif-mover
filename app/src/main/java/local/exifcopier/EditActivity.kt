package local.exifcopier

import android.app.Activity
import android.app.AlertDialog
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.text.InputType
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.exifinterface.media.ExifInterface

class EditActivity : Activity() {
    private lateinit var uri: Uri
    private val inputs = LinkedHashMap<String, EditText>()
    private lateinit var latitude: EditText
    private lateinit var longitude: EditText
    private lateinit var altitude: EditText
    private lateinit var save: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val raw = intent.getStringExtra("uri")
        if (raw == null) { finish(); return }
        uri = Uri.parse(raw)
        buildUi()
        load()
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun buildUi() {
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(20), dp(20), dp(30))
        }
        content.addView(TextView(this).apply {
            text = "手动编辑 EXIF"
            textSize = 26f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(getColor(R.color.text_primary))
        })
        content.addView(TextView(this).apply {
            text = "留空的普通字段会被删除；时间格式为 yyyy:MM:dd HH:mm:ss。\nGPS 经纬度需同时填写，留空则不改变原 GPS。"
            background = getDrawable(R.drawable.bg_info)
            setTextColor(getColor(R.color.text_secondary))
            setPadding(dp(13), dp(12), dp(13), dp(12))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(8); bottomMargin = dp(16) }
        })
        for ((tag, label) in ExifTags.editable) {
            content.addView(TextView(this).apply {
                text = label
                textSize = 13f
                setTextColor(getColor(R.color.text_secondary))
            })
            val input = EditText(this).apply {
                hint = when (tag) {
                    "DateTimeOriginal", "DateTimeDigitized", "DateTime" -> "2026:12:28 21:30:00"
                    else -> label
                }
                inputType = InputType.TYPE_CLASS_TEXT
                setSingleLine(true)
                textSize = 15f
                setTextColor(getColor(R.color.text_primary))
                setHintTextColor(getColor(R.color.text_hint))
                setPadding(dp(13), 0, dp(13), 0)
                background = getDrawable(R.drawable.bg_edittext)
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(14) }
            }
            inputs[tag] = input
            content.addView(input)
        }
        content.addView(TextView(this).apply {
            text = "位置信息（GPS）"
            textSize = 19f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(getColor(R.color.text_primary))
            setPadding(0, dp(8), 0, dp(10))
        })
        latitude = addNumberField(content, "GPS 纬度", "如 31.230416")
        longitude = addNumberField(content, "GPS 经度", "如 121.473701")
        altitude = addNumberField(content, "GPS 海拔（米，可留空）", "如 12.5")
        save = Button(this).apply {
            text = "保存到原照片"
            isEnabled = false
            setTextColor(getColor(R.color.white))
            textSize = 15f
            minHeight = dp(52)
            stateListAnimator = null
            background = getDrawable(R.drawable.bg_button_primary)
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(14) }
            setOnClickListener { confirmSave() }
        }
        content.addView(save)
        val scroll = ScrollView(this).apply {
            setBackgroundColor(getColor(R.color.window_bg))
            addView(content)
        }
        SystemBars.apply(scroll, content, baseTop = content.paddingTop, baseBottom = content.paddingBottom)
        setContentView(scroll)
    }

    private fun addNumberField(parent: LinearLayout, label: String, hintText: String): EditText {
        parent.addView(TextView(this).apply {
            text = label
            setTextColor(getColor(R.color.text_secondary))
        })
        return EditText(this).apply {
            hint = hintText
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL or InputType.TYPE_NUMBER_FLAG_SIGNED
            textSize = 15f
            setTextColor(getColor(R.color.text_primary))
            setHintTextColor(getColor(R.color.text_hint))
            setPadding(dp(13), 0, dp(13), 0)
            background = getDrawable(R.drawable.bg_edittext)
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(14) }
            parent.addView(this)
        }
    }

    private fun load() {
        Thread {
            try {
                val exif = contentResolver.openInputStream(uri)?.use { ExifInterface(it) }
                    ?: throw IllegalArgumentException("无法打开源照片")
                val values = ExifTags.editable.keys.associateWith { exif.getAttribute(it) ?: "" }
                val latLong = exif.latLong
                val alt = exif.getAltitude(Double.NaN)
                runOnUiThread {
                    values.forEach { (tag, value) -> inputs[tag]?.setText(value) }
                    latLong?.let {
                        latitude.setText(it[0].toString())
                        longitude.setText(it[1].toString())
                    }
                    if (!alt.isNaN()) altitude.setText(alt.toString())
                    save.isEnabled = true
                }
            } catch (e: Exception) {
                runOnUiThread {
                    Toast.makeText(this, "读取失败：${e.message}", Toast.LENGTH_LONG).show()
                    finish()
                }
            }
        }.start()
    }

    private fun confirmSave() {
        val values = inputs.mapValues { it.value.text.toString().trim() }
        for (tag in listOf("DateTimeOriginal", "DateTimeDigitized", "DateTime")) {
            val value = values[tag] ?: ""
            if (value.isNotEmpty() && !Regex("\\d{4}:\\d{2}:\\d{2} \\d{2}:\\d{2}:\\d{2}").matches(value)) {
                Toast.makeText(this, "${ExifTags.editable[tag]}格式不正确", Toast.LENGTH_LONG).show()
                return
            }
        }
        values["Orientation"]?.let {
            if (it.isNotEmpty() && (it.toIntOrNull() ?: 0) !in 1..8) {
                Toast.makeText(this, "方向应为 1–8", Toast.LENGTH_LONG).show()
                return
            }
        }
        AlertDialog.Builder(this)
            .setTitle("保存修改？")
            .setMessage("将直接修改源照片的 EXIF，请先备份重要照片。")
            .setNegativeButton("取消", null)
            .setPositiveButton("保存") { _, _ -> save(values) }
            .show()
    }

    private fun save(values: Map<String, String>) {
        val lat = latitude.text.toString().trim()
        val lon = longitude.text.toString().trim()
        val alt = altitude.text.toString().trim()
        save.isEnabled = false
        Thread {
            try {
                ExifRepository.saveEdits(this, uri, values, lat, lon, alt)
                runOnUiThread {
                    Toast.makeText(this, "EXIF 已保存", Toast.LENGTH_SHORT).show()
                    setResult(RESULT_OK)
                    finish()
                }
            } catch (e: Exception) {
                runOnUiThread {
                    save.isEnabled = true
                    AlertDialog.Builder(this).setTitle("保存失败").setMessage(e.message ?: e.javaClass.simpleName)
                        .setPositiveButton("知道了", null).show()
                }
            }
        }.start()
    }
}
