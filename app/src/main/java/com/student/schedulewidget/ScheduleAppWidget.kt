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
        private val bells = arrayOf(
            intArrayOf(8 * 60 + 30, 10 * 60 + 0),
            intArrayOf(10 * 60 + 10, 11 * 60 + 40),
            intArrayOf(12 * 60 + 0, 13 * 60 + 30),
            intArrayOf(13 * 60 + 40, 15 * 60 + 10),
            intArrayOf(15 * 60 + 20, 16 * 60 + 50),
            intArrayOf(17 * 60 + 0, 18 * 60 + 30)
        )

        fun updateAppWidget(context: Context, appWidgetManager: AppWidgetManager, appWidgetId: Int) {
            val views = RemoteViews(context.packageName, R.layout.widget_layout)

            // Открывать приложение при нажатии на виджет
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
                views.setTextViewText(R.id.widget_sub, "Отдыхай перед новой неделей")
                appWidgetManager.updateAppWidget(appWidgetId, views)
                return
            }

            val dayIdx = dow - Calendar.MONDAY
            val prefs = context.getSharedPreferences("schedule_prefs", Context.MODE_PRIVATE)

            var mainText = "Пары на сегодня закончились"
            var subText = "1: 8:30 | 2: 10:10 | 3: 12:00 | 4: 13:40"
            var colorHex = "#94A3B8"

            for (i in bells.indices) {
                val start = bells[i][0]
                val end = bells[i][1]
                val savedSubj = prefs.getString("d${dayIdx}_p$i", "")?.trim() ?: ""
                val subjName = if (savedSubj.isNotEmpty()) savedSubj else "${i + 1} пара"

                if (nowMins in start until end) {
                    val left = end - nowMins
                    mainText = "Сейчас: $subjName"
                    subText = "${i + 1} пара • До звонка $left мин."
                    colorHex = "#4ADE80"
                    break
                } else if (nowMins < start) {
                    val toStart = start - nowMins
                    val breakName = when (i) {
                        0 -> "До 1 пары"
                        2 -> "Большая перемена (20 мин)"
                        else -> "Перемена"
                    }
                    mainText = "$breakName: $toStart мин."
                    subText = "Далее: $subjName"
                    colorHex = "#FBBF24"
                    break
                }
            }

            views.setTextViewText(R.id.widget_status, mainText)
            views.setTextColor(R.id.widget_status, Color.parseColor(colorHex))
            views.setTextViewText(R.id.widget_sub, subText)
            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }
}
