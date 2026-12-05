package com.student.schedulewidget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.ViewGroup
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import java.io.File
import java.io.FileOutputStream
import java.util.Calendar

class MainActivity : AppCompatActivity() {

    private val days = arrayOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб")
    private val normalTimes = arrayOf(
        "08:30–10:00", "10:10–11:40", "12:00–13:30",
        "13:40–15:10", "15:20–16:50", "17:00–18:30"
    )
    private val shortTimes = arrayOf(
        "08:30–09:40", "09:50–11:00", "11:10–12:20",
        "12:30–13:40", "13:50–15:00", "15:10–16:20"
    )

    private var selectedDay = 0
    private val timeLabels = mutableListOf<TextView>()
    private val edits = mutableListOf<EditText>()
    private val dayButtons = mutableListOf<Button>()
    private lateinit var photoView: ImageView
    private var isUpdatingFields = false

    private val pickImage = registerForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        uri?.let { saveImageLocally(it) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val cal = Calendar.getInstance()
        val dow = cal.get(Calendar.DAY_OF_WEEK)
        selectedDay = if (dow in Calendar.MONDAY..Calendar.SATURDAY) dow - Calendar.MONDAY else 0

        val scroll = ScrollView(this).apply {
            setBackgroundColor(Color.parseColor("#0F172A"))
        }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(40, 60, 40, 60)
        }
        scroll.addView(root)

        val title = TextView(this).apply {
            text = "Моё расписание"
            textSize = 24f
            setTextColor(Color.WHITE)
            setPadding(0, 0, 0, 30)
        }
        root.addView(title)

        val daysRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, 0, 0, 30)
        }
        for (i in days.indices) {
            val btn = Button(this).apply {
                text = days[i]
                textSize = 13f
                setPadding(10, 10, 10, 10)
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    setMargins(4, 0, 4, 0)
                }
                setOnClickListener { selectDay(i) }
            }
            dayButtons.add(btn)
            daysRow.addView(btn)
        }
        root.addView(daysRow)

        for (i in 0..5) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, 10, 0, 10)
            }
            val timeLbl = TextView(this).apply {
                text = "${i + 1}. ${normalTimes[i]}"
                setTextColor(Color.parseColor("#38BDF8"))
                textSize = 13f
                width = 270
            }
            val edit = EditText(this).apply {
                hint = "Название пары..."
                setHintTextColor(Color.parseColor("#64748B"))
                setTextColor(Color.WHITE)
                setBackgroundColor(Color.parseColor("#1E293B"))
                setPadding(24, 20, 24, 20)
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                addTextChangedListener(object : TextWatcher {
                    override fun afterTextChanged(s: Editable?) {
                        if (!isUpdatingFields) saveSubject(selectedDay, i, s.toString())
                    }
                    override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                    override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
                })
            }
            timeLabels.add(timeLbl)
            edits.add(edit)
            row.addView(timeLbl)
            row.addView(edit)
            root.addView(row)
        }

        val photoBtn = Button(this).apply {
            text = "🖼️ Загрузить фото расписания"
            setBackgroundColor(Color.parseColor("#0284C7"))
            setTextColor(Color.WHITE)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, 40, 0, 20) }
            setOnClickListener { pickImage.launch("image/*") }
        }
        root.addView(photoBtn)

        photoView = ImageView(this).apply {
            adjustViewBounds = true
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
        root.addView(photoView)

        setContentView(scroll)
        selectDay(selectedDay)
        loadSavedPhoto()
        updateWidgetNow()
    }

    private fun selectDay(dayIdx: Int) {
        selectedDay = dayIdx
        val prefs = getSharedPreferences("schedule_prefs", Context.MODE_PRIVATE)
        val isSaturday = (dayIdx == 5)
        val currentTimes = if (isSaturday) shortTimes else normalTimes

        isUpdatingFields = true
        for (i in 0..5) {
            timeLabels[i].text = "${i + 1}. ${currentTimes[i]}"
            edits[i].setText(prefs.getString("d${dayIdx}_p$i", ""))
        }
        isUpdatingFields = false

        for (i in dayButtons.indices) {
            dayButtons[i].setBackgroundColor(
                if (i == dayIdx) Color.parseColor("#0284C7") else Color.parseColor("#1E293B")
            )
            dayButtons[i].setTextColor(Color.WHITE)
        }
    }

    private fun saveSubject(dayIdx: Int, pairIdx: Int, text: String) {
        getSharedPreferences("schedule_prefs", Context.MODE_PRIVATE)
            .edit()
            .putString("d${dayIdx}_p$pairIdx", text)
            .apply()
        updateWidgetNow()
    }

    private fun saveImageLocally(uri: Uri) {
        try {
            val file = File(filesDir, "schedule_photo.jpg")
            contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(file).use { output -> input.copyTo(output) }
            }
            loadSavedPhoto()
        } catch (e: Exception) {
            Toast.makeText(this, "Ошибка загрузки фото", Toast.LENGTH_SHORT).show()
        }
    }

    private fun loadSavedPhoto() {
        val file = File(filesDir, "schedule_photo.jpg")
        if (file.exists()) {
            photoView.setImageURI(null)
            photoView.setImageURI(Uri.fromFile(file))
        }
    }

    private fun updateWidgetNow() {
        val intent = Intent(this, ScheduleAppWidget::class.java).apply {
            action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
            val ids = AppWidgetManager.getInstance(application)
                .getAppWidgetIds(ComponentName(application, ScheduleAppWidget::class.java))
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
        }
        sendBroadcast(intent)
    }
}
