package com.example.japancompanion

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

data class Expense(val date: String, val amount: Double, val category: String, val note: String)

class MainActivity : Activity() {
    private val limit = 15000.0
    private val prefs by lazy { getSharedPreferences("japan_companion", Context.MODE_PRIVATE) }
    private lateinit var root: LinearLayout
    private lateinit var amountInput: EditText
    private lateinit var categoryInput: EditText
    private lateinit var smsInput: EditText

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        createNotificationChannel()
        requestNotificationPermission()
        buildScreen()
        handleSharedText(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleSharedText(intent)
    }

    private fun buildScreen() {
        val scroll = ScrollView(this)
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 24, 24, 32)
            setBackgroundColor(Color.rgb(247, 249, 252))
        }
        scroll.addView(root)
        setContentView(scroll)

        text("Japan Companion", 28, Color.rgb(23, 54, 93), true)
        text("TODAY'S JAPANESE WORD", 13, Color.DKGRAY, true)
        val word = WordOfDay.forToday()
        text(word.kanji, 42, Color.rgb(23, 54, 93), true)
        text("${word.kana} · ${word.romaji} · ${word.meaning}", 18, Color.DKGRAY, false)
        text("Try saying it aloud, then tap Reveal on your home-screen widget.", 14, Color.GRAY, false)
        divider()

        text("Monthly expenses", 22, Color.rgb(23, 54, 93), true)
        text("Spending cap: ₹15,000 · Investment and Japan savings are tracked separately.", 14, Color.DKGRAY, false)
        val total = monthTotal(expenses())
        text("${rupees(total)} spent of ${rupees(limit)}", 20, Color.BLACK, true)
        val progress = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 1000
            progress = ((total / limit).coerceIn(0.0, 1.0) * 1000).toInt()
            progressTintList = android.content.res.ColorStateList.valueOf(if (total >= limit) Color.RED else Color.rgb(49, 112, 82))
        }
        root.addView(progress, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 18))
        text(when {
            total >= limit -> "You have reached your monthly spending cap."
            total >= limit * .9 -> "Warning: over 90% of your spending cap is used."
            total >= limit * .8 -> "Heads up: over 80% of your spending cap is used."
            else -> "Remaining: ${rupees(limit - total)}"
        }, 15, Color.DKGRAY, false)
        divider()

        text("Add an expense", 20, Color.rgb(23, 54, 93), true)
        amountInput = edit("Amount in ₹", "numberDecimal")
        categoryInput = edit("Category (for example, Food)")
        button("Save expense") { saveManualExpense() }
        divider()

        text("Import from a bank SMS", 20, Color.rgb(23, 54, 93), true)
        text("In your Messages app, use Share on a transaction text and choose Japan Companion. Nothing reads your inbox automatically.", 14, Color.DKGRAY, false)
        smsInput = edit("Or paste a debited SMS here")
        button("Review transaction") { reviewSms(smsInput.text.toString()) }
        divider()
        text("Recent expenses", 20, Color.rgb(23, 54, 93), true)
        expenses().takeLast(8).asReversed().forEach { text("${it.date}  ${it.category}  ${rupees(it.amount)}${if (it.note.isBlank()) "" else " · ${it.note.take(42)}"}", 14, Color.DKGRAY, false) }
        if (expenses().isEmpty()) text("No expenses logged yet.", 14, Color.GRAY, false)
    }

    private fun handleSharedText(intent: Intent?) {
        if (intent?.action == Intent.ACTION_SEND && intent.type == "text/plain") {
            val shared = intent.getStringExtra(Intent.EXTRA_TEXT).orEmpty()
            reviewSms(shared)
        }
    }

    private fun reviewSms(message: String) {
        val parsed = parseDebitedAmount(message)
        if (parsed == null) {
            Toast.makeText(this, "Couldn't find a debited transaction amount. You can enter it manually.", Toast.LENGTH_LONG).show()
            return
        }
        val category = EditText(this).apply { hint = "Category (optional)"; setText("Bank transaction") }
        AlertDialog.Builder(this)
            .setTitle("Confirm transaction")
            .setMessage("Found a debit of ${rupees(parsed)}. Save it to this month's expenses?")
            .setView(category)
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Save") { _, _ -> addExpense(parsed, category.text.toString().ifBlank { "Bank transaction" }, "Shared bank SMS"); buildScreen() }
            .show()
    }

    private fun parseDebitedAmount(message: String): Double? {
        if (!message.contains("debit", ignoreCase = true) && !message.contains("spent", ignoreCase = true)) return null
        val patterns = listOf(
            Regex("(?i)(?:INR|Rs\\.?|₹)\\s*([0-9,]+(?:\\.[0-9]{1,2})?)"),
            Regex("(?i)(?:debited|spent)[^0-9]{0,25}([0-9,]+(?:\\.[0-9]{1,2})?)")
        )
        val value = patterns.firstNotNullOfOrNull { it.find(message)?.groupValues?.getOrNull(1) } ?: return null
        return value.replace(",", "").toDoubleOrNull()?.takeIf { it > 0 }
    }

    private fun saveManualExpense() {
        val amount = amountInput.text.toString().replace(",", "").toDoubleOrNull()
        if (amount == null || amount <= 0) {
            amountInput.error = "Enter an amount greater than zero"
            return
        }
        addExpense(amount, categoryInput.text.toString().ifBlank { "Other" }, "")
        buildScreen()
    }

    private fun addExpense(amount: Double, category: String, note: String) {
        val before = monthTotal(expenses())
        val all = expenses().toMutableList()
        all.add(Expense(LocalDate.now().toString(), amount, category, note))
        val json = JSONArray()
        all.forEach { json.put(JSONObject().put("date", it.date).put("amount", it.amount).put("category", it.category).put("note", it.note)) }
        prefs.edit().putString("expenses", json.toString()).apply()
        val after = monthTotal(all)
        val crossed = listOf(80, 90, 100).lastOrNull { before < limit * it / 100.0 && after >= limit * it / 100.0 }
        if (crossed != null) sendBudgetNotification(crossed, after)
        updateWidgets()
    }

    private fun sendBudgetNotification(percent: Int, total: Double) {
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        val manager = getSystemService(NotificationManager::class.java)
        val launch = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val notification = android.app.Notification.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_dialog_alert)
            .setContentTitle(if (percent >= 100) "Monthly spending cap reached" else "$percent% of monthly cap used")
            .setContentText("You've logged ${rupees(total)} of your ₹15,000 spending limit.")
            .setContentIntent(launch)
            .setAutoCancel(true)
            .build()
        manager.notify(percent, notification)
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= 26) getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL, "Budget alerts", NotificationManager.IMPORTANCE_DEFAULT).apply { description = "Alerts when logged monthly spending approaches the spending cap" }
        )
    }

    private fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 17)
        }
    }

    private fun expenses(): List<Expense> {
        val array = runCatching { JSONArray(prefs.getString("expenses", "[]")) }.getOrDefault(JSONArray())
        return (0 until array.length()).mapNotNull { i ->
            runCatching { array.getJSONObject(i).let { Expense(it.getString("date"), it.getDouble("amount"), it.getString("category"), it.optString("note")) } }.getOrNull()
        }
    }

    private fun monthTotal(list: List<Expense>): Double {
        val month = YearMonth.now().toString()
        return list.filter { it.date.startsWith(month) }.sumOf { it.amount }
    }

    private fun updateWidgets() {
        val manager = android.appwidget.AppWidgetManager.getInstance(this)
        val ids = manager.getAppWidgetIds(android.content.ComponentName(this, DailyWordWidget::class.java))
        DailyWordWidget().onUpdate(this, manager, ids)
    }

    private fun edit(hintText: String, input: String = "text"): EditText = EditText(this).apply {
        hint = hintText
        if (input == "numberDecimal") inputType = android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL
        root.addView(this, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
    }

    private fun text(value: String, size: Int, color: Int, bold: Boolean) {
        root.addView(TextView(this).apply {
            text = value
            textSize = size.toFloat()
            setTextColor(color)
            if (bold) setTypeface(typeface, android.graphics.Typeface.BOLD)
            setPadding(0, 7, 0, 7)
        })
    }

    private fun button(label: String, action: () -> Unit) {
        root.addView(Button(this).apply { text = label; setOnClickListener { action() } })
    }

    private fun divider() {
        root.addView(android.view.View(this).apply { setBackgroundColor(Color.LTGRAY) }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 1).apply { setMargins(0, 16, 0, 16) })
    }

    private fun rupees(value: Double) = String.format(Locale("en", "IN"), "₹%,.0f", value)

    companion object { private const val CHANNEL = "budget_alerts" }
}
