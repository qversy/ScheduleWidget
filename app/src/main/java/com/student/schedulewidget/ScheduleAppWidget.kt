package com.student.schedulewidget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.widget.RemoteViews
import java.util.Calendar

class ScheduleAppWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (appWidgetId in appWidgetIds) {
            updateAppWidget(context, appWidgetManager, appWidgetId)
        }
        scheduleNextMinuteTick(context)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val mgr = AppWidgetManager.getInstance(context)
        val ids = mgr.getAppWidgetIds(ComponentName(context, ScheduleAppWidget::class.java))
        for (id in ids) {
            updateAppWidget(context, mgr, id)
        }
        scheduleNextMinuteTick(context)
    }

    private fun scheduleNextMinuteTick(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, ScheduleAppWidget::class.java).apply {
            action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val nextMinute = ((System.currentTimeMillis() / 60000) + 1) * 60000
        alarmManager.set(AlarmManager.RTC, nextMinute, pendingIntent)
    }

    companion object {
        private val fullDayNames = arrayOf(
            "Понедельник", "Вторник", "Среда", "Четверг", "Пятница", "Суббота"
        )

        private val normalBells = arrayOf(
            intArrayOf(8 * 60 + 30, 10 * 60 + 0),
            intArrayOf(10 * 60 + 10, 11 * 60 + 40),
            intArrayOf(12 * 60 + 0, 13 * 60 + 30),
            intArrayOf(13 * 60 + 40, 15 * 60 + 10),
            intArrayOf(15 * 60 + 20, 16 * 60 + 50),
            intArrayOf(17 * 60 + 0, 18 * 60 + 30)
        )

        private val shortBells = arrayOf(
            intArrayOf(8 * 60 + 30, 9 * 60 + 40),
            intArrayOf(9 * 60 + 50, 11 * 60 + 0),
            intArrayOf(11 * 60 + 10, 12 * 60 + 20),
            intArrayOf(12 * 60 + 30, 13 * 60 + 40),
            intArrayOf(13 * 60 + 50, 15 * 60 + 0),
            intArrayOf(15 * 60 + 10, 16 * 60 + 20)
        )

        private val normalStr = arrayOf(
            "08:30–10:00", "10:10–11:40", "12:00–13:30",
            "13:40–15:10", "15:20–16:50", "17:00–18:30"
        )

        private val shortStr = arrayOf(
            "08:30–09:40", "09:50–11:00", "11:10–12:20",
            "12:30–13:40", "13:50–15:00", "15:10–16:20"
        )

        fun updateAppWidget(context: Context, appWidgetManager: AppWidgetManager, appWidgetId: Int) {
            val views = RemoteViews(context.packageName, R.layout.widget_layout)

            val openAppIntent = Intent(context, MainActivity::class.java)
            val pendingOpen = PendingIntent.getActivity(
                context, 0, openAppIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_root, pendingOpen)

            val cal = Calendar.getInstance()
            val dow = cal.get(Calendar.DAY_OF_WEEK)
            val nowMins = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)

            if (dow == Calendar.SUNDAY) {
                views.setTextViewText(R.id.widget_status, "Воскресенье — выходной 🎉")
                views.setTextColor(R.id.widget_status, Color.parseColor("#4ADE80"))
                views.setTextViewText(R.id.widget_time_normal, "Обычн.: 08:30–10:00")
                views.setTextViewText(R.id.widget_time_short, "Сокр.: 08:30–09:40")
                appWidgetManager.updateAppWidget(appWidgetId, views)
                return
            }

            val dayIdx = dow - Calendar.MONDAY
            val dayName = fullDayNames[dayIdx]
            val isSaturday = (dow == Calendar.SATURDAY)
            val activeBells = if (isSaturday) shortBells else normalBells
            val prefs = context.getSharedPreferences("schedule_prefs", Context.MODE_PRIVATE)

            var mainText = "$dayName: Пары закончились"
            var line1 = "Обычн.: 08:30–10:00"
            var line2 = "Сокр.: 08:30–09:40"
            var colorHex = "#94A3B8"

            for (i in activeBells.indices) {
                val start = activeBells[i][0]
                val end = activeBells[i][1]
                val savedSubj = prefs.getString("d${dayIdx}_p$i", "")?.trim() ?: ""
                val subjName = if (savedSubj.isNotEmpty()) savedSubj else "${i + 1} пара"

                if (nowMins in start until end) {
                    val left = end - nowMins
                    mainText = "$dayName: $subjName ($left мин.)"
                    line1 = "Обычн.: ${normalStr[i]}"
                    line2 = "Сокр.: ${shortStr[i]}"
                    colorHex = "#4ADE80"
                    break
                } else if (nowMins < start) {
                    val toStart = start - nowMins
                    val breakLabel = when {
                        i == 0 -> "$dayName: до 1 пары $toStart мин."
                        !isSaturday && i == 2 -> "Длинная перемена ($toStart мин.) → $subjName"
                        else -> "Перемена ($toStart мин.) → $subjName"
                    }
                    mainText = breakLabel
                    line1 = "Обычн.: ${normalStr[i]}"
                    line2 = "Сокр.: ${shortStr[i]}"
                    colorHex = "#FBBF24"
                    break
                }
            }

            views.setTextViewText(R.id.widget_status, mainText)
            views.setTextColor(R.id.widget_status, Color.parseColor(colorHex))
            views.setTextViewText(R.id.widget_time_normal, line1)
            views.setTextViewText(R.id.widget_time_short, line2)
            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }
}
