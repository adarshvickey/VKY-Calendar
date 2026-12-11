package com.vky.calendar

import android.app.*
import android.content.*
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.*
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.*

data class CalendarEvent(val id: Long, val title: String, val note: String, val date: Long)

class MainActivity : Activity() {
    private val prefs by lazy { getSharedPreferences("vky_calendar", MODE_PRIVATE) }
    private val events = mutableListOf<CalendarEvent>()
    private lateinit var list: LinearLayout
    private lateinit var calendar: CalendarView
    private var selectedDay = dayStart(System.currentTimeMillis())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        loadEvents()
        if (android.os.Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 20)
        }
        buildScreen()
        renderEvents()
    }

    private fun buildScreen() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(20, 24, 20, 16)
            setBackgroundColor(Color.rgb(13, 17, 28))
        }
        val heading = TextView(this).apply {
            text = "VKY Calendar"
            textSize = 28f; setTextColor(Color.WHITE); gravity = Gravity.CENTER_VERTICAL
            setPadding(4, 4, 4, 14)
        }
        root.addView(heading)
        val subtitle = TextView(this).apply {
            text = "YOUR DAYS, BEAUTIFULLY ORGANISED"
            textSize = 11f; setTextColor(Color.rgb(145, 160, 190)); setPadding(4, 0, 4, 14)
        }
        root.addView(subtitle)
        calendar = CalendarView(this).apply {
            setBackgroundColor(Color.rgb(24, 31, 48))
            date = selectedDay
            setOnDateChangeListener { _, year, month, day ->
                val c = Calendar.getInstance().apply { set(year, month, day, 0, 0, 0); set(Calendar.MILLISECOND, 0) }
                selectedDay = c.timeInMillis
                renderEvents()
            }
        }
        root.addView(calendar, LinearLayout.LayoutParams(-1, 340))
        val row = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(2, 18, 2, 10)
        }
        val dayTitle = TextView(this).apply {
            text = "AGENDA"
            textSize = 13f; setTextColor(Color.rgb(150, 178, 230))
        }
        row.addView(dayTitle, LinearLayout.LayoutParams(0, -2, 1f))
        val add = Button(this).apply {
            text = "+ Add event"
            setOnClickListener { showEventDialog(null) }
        }
        row.addView(add)
        root.addView(row)
        val scroll = ScrollView(this)
        list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        scroll.addView(list)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)
    }

    private fun renderEvents() {
        list.removeAllViews()
        val heading = TextView(this).apply {
            text = SimpleDateFormat("EEEE, d MMMM", Locale.getDefault()).format(Date(selectedDay))
            textSize = 18f; setTextColor(Color.WHITE); setPadding(4, 8, 4, 14)
        }
        list.addView(heading)
        val todays = events.filter { dayStart(it.date) == selectedDay }.sortedBy { it.date }
        if (todays.isEmpty()) {
            list.addView(TextView(this).apply {
                text = "Nothing planned. Enjoy the free time ✨"
                textSize = 14f; setTextColor(Color.LTGRAY); setPadding(4, 20, 4, 20)
            })
        }
        todays.forEach { event ->
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(16, 14, 16, 14)
                setBackgroundColor(Color.rgb(29, 39, 59))
            }
            val title = TextView(this).apply {
                text = event.title; textSize = 17f; setTextColor(Color.WHITE)
            }
            card.addView(title)
            if (event.note.isNotBlank()) card.addView(TextView(this).apply {
                text = event.note; textSize = 13f; setTextColor(Color.rgb(180, 192, 212)); setPadding(0, 6, 0, 0)
            })
            val actions = LinearLayout(this).apply { gravity = Gravity.END }
            actions.addView(Button(this).apply { text = "Edit"; setOnClickListener { showEventDialog(event) } })
            actions.addView(Button(this).apply { text = "Delete"; setOnClickListener {
                events.removeAll { it.id == event.id }; saveEvents(); renderEvents()
            } })
            card.addView(actions)
            val lp = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 12 }
            list.addView(card, lp)
        }
    }

    private fun showEventDialog(existing: CalendarEvent?) {
        val panel = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(24, 8, 24, 4) }
        val title = EditText(this).apply { hint = "Event title"; setSingleLine(); setText(existing?.title ?: "") }
        val note = EditText(this).apply { hint = "Notes (optional)"; setText(existing?.note ?: "") }
        val date = DatePicker(this).apply {
            val c = Calendar.getInstance().apply { timeInMillis = existing?.date ?: selectedDay }
            init(c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH), null)
        }
        panel.addView(title); panel.addView(note); panel.addView(date)
        AlertDialog.Builder(this).setTitle(if (existing == null) "New event" else "Edit event")
            .setView(panel).setNegativeButton("Cancel", null)
            .setPositiveButton("Save") { _, _ ->
                val c = Calendar.getInstance().apply {
                    set(date.year, date.month, date.dayOfMonth, 9, 0, 0); set(Calendar.MILLISECOND, 0)
                }
                val item = CalendarEvent(existing?.id ?: System.currentTimeMillis(), title.text.toString().trim().ifBlank { "Untitled event" }, note.text.toString().trim(), c.timeInMillis)
                if (existing != null) events.removeAll { it.id == existing.id }
                events.add(item); saveEvents(); scheduleReminder(item)
                selectedDay = dayStart(item.date); calendar.date = selectedDay; renderEvents()
            }.show()
    }

    private fun scheduleReminder(event: CalendarEvent) {
        val intent = Intent(this, ReminderReceiver::class.java).putExtra("title", event.title).putExtra("id", event.id.toInt())
        val pending = PendingIntent.getBroadcast(this, event.id.toInt(), intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val trigger = event.date - 10 * 60 * 1000L
        if (trigger > System.currentTimeMillis()) {
            val alarm = getSystemService(ALARM_SERVICE) as AlarmManager
            try { alarm.set(AlarmManager.RTC_WAKEUP, trigger, pending) } catch (_: SecurityException) { }
        }
    }

    private fun loadEvents() {
        try {
            val array = JSONArray(prefs.getString("events", "[]"))
            for (i in 0 until array.length()) {
                val o = array.getJSONObject(i)
                events.add(CalendarEvent(o.getLong("id"), o.getString("title"), o.optString("note"), o.getLong("date")))
            }
        } catch (_: Exception) { }
    }
    private fun saveEvents() {
        val array = JSONArray()
        events.forEach { e -> array.put(JSONObject().put("id", e.id).put("title", e.title).put("note", e.note).put("date", e.date)) }
        prefs.edit().putString("events", array.toString()).apply()
    }
    private fun dayStart(time: Long): Long = Calendar.getInstance().apply {
        timeInMillis = time; set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }.timeInMillis
}
