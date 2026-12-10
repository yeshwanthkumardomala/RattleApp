package com.dyk.rattle.work

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.RemoteInput
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.dyk.rattle.MainActivity
import com.dyk.rattle.R
import com.dyk.rattle.capture.Notifier
import com.dyk.rattle.capture.Perms
import com.dyk.rattle.core.Money
import com.dyk.rattle.core.Periods
import com.dyk.rattle.core.QuickParse
import com.dyk.rattle.data.Expense
import com.dyk.rattle.data.Prefs
import com.dyk.rattle.data.Reminder
import com.dyk.rattle.data.Repo
import com.dyk.rattle.data.Source
import com.dyk.rattle.reports.Reports
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.YearMonth

private val bg = CoroutineScope(SupervisorJob() + Dispatchers.IO)

/** Hourly when online and battery is not low: two-way Google Sheets / PC sync. */
class SyncWorker(c: Context, p: WorkerParameters) : CoroutineWorker(c, p) {
    companion object {
        fun schedule(c: Context) {
            val req = PeriodicWorkRequestBuilder<SyncWorker>(Duration.ofMinutes(60))
                .setConstraints(androidx.work.Constraints.Builder().setRequiredNetworkType(androidx.work.NetworkType.CONNECTED).setRequiresBatteryNotLow(true).build()).build()
            WorkManager.getInstance(c).enqueueUniquePeriodicWork("sheets_sync", ExistingPeriodicWorkPolicy.UPDATE, req)
        }
    }
    override suspend fun doWork(): Result {
        Prefs.init(applicationContext); Repo.init(applicationContext)
        if (!Prefs.now.sheetsOn || Prefs.now.sheetsUrl.isBlank()) return Result.success()
        return if (com.dyk.rattle.sync.Sheets.sync().isSuccess) Result.success() else Result.retry()
    }
}

/** Once a day (~9 AM): bill reminders and the automatic monthly PDF on the 1st. */
class DailyWorker(c: Context, p: WorkerParameters) : CoroutineWorker(c, p) {
    companion object {
        fun schedule(c: Context) {
            val now = LocalDateTime.now(Periods.zone)
            var next = now.toLocalDate().atTime(LocalTime.of(9, 0))
            if (!next.isAfter(now)) next = next.plusDays(1)
            val req = PeriodicWorkRequestBuilder<DailyWorker>(Duration.ofHours(24)).setInitialDelay(Duration.between(now, next)).build()
            WorkManager.getInstance(c).enqueueUniquePeriodicWork("daily", ExistingPeriodicWorkPolicy.UPDATE, req)
        }
    }

    override suspend fun doWork(): Result {
        Prefs.init(applicationContext); Repo.init(applicationContext)
        Alerts.reminders(applicationContext)
        if (Prefs.now.autoUpdate) com.dyk.rattle.system.Updater.check(force = true).getOrNull()?.let { Alerts.updateReady(applicationContext, it) }
        if (Prefs.now.sheetsOn && Prefs.now.sheetsUrl.isNotBlank()) com.dyk.rattle.sync.Sheets.sync()
        val today = LocalDate.now(Periods.zone)
        val last = YearMonth.from(today).minusMonths(1)
        if (Prefs.now.autoReport && today.dayOfMonth <= 3 && Prefs.now.lastAutoReport != last.toString() && Repo.sum(Periods.month(last)) > 0) {
            Prefs.edit { putString("last_auto_report", last.toString()) }
            Alerts.reportReady(applicationContext, last)
        }
        return Result.success()
    }
}

object Alerts {
    private const val ID_BUDGET = 3001
    private const val ID_UNUSUAL = 3002
    private const val ID_REPORT = 3003
    private const val ID_UPDATE = 3004
    fun reminderId(id: Long) = (4000 + id % 900).toInt()

    private fun nm(c: Context) = c.getSystemService(NotificationManager::class.java)
    private fun open(c: Context, code: Int, extra: Pair<String, String>? = null) = PendingIntent.getActivity(c, code,
        Intent(c, MainActivity::class.java).apply { extra?.let { putExtra(it.first, it.second) } }, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

    /** After a new expense: budget 80 % / 100 % crossings and unusually large spends. */
    fun afterSave(c: Context, e: Expense) {
        val s = Prefs.now
        if (!s.alertsOn || !Perms.canNotify(c)) return
        val cur = s.currency
        val month = Periods.thisMonth()
        val budgets = Repo.budgets()
        fun crossed(spentNow: Long, budget: Long): Int? {
            val before = spentNow - e.amount
            return when { before < budget && spentNow >= budget -> 100; before < budget * 8 / 10 && spentNow >= budget * 8 / 10 -> 80; else -> null }
        }
        val messages = ArrayList<String>()
        budgets[""]?.let { b -> crossed(Repo.sum(month), b)?.let { p -> messages += if (p == 100) "You've used your whole monthly budget of ${Money.format(b, cur)}." else "You've used 80% of your monthly budget (${Money.format(b, cur)})." } }
        budgets[e.category]?.let { b ->
            val spent = Repo.byCategory(month).firstOrNull { it.first == e.category }?.second ?: 0
            val label = Repo.categoryLabel(e.category, Repo.categoryMap())
            crossed(spent, b)?.let { p -> messages += if (p == 100) "$label budget used up (${Money.format(b, cur)})." else "80% of your $label budget is used." }
        }
        if (messages.isNotEmpty()) nm(c).notify(ID_BUDGET, Notification.Builder(c, Notifier.CH_ALERTS).setSmallIcon(R.drawable.ic_notif)
            .setContentTitle("Budget alert").setContentText(messages.first()).setStyle(Notification.BigTextStyle().bigText(messages.joinToString("\n")))
            .setAutoCancel(true).setContentIntent(open(c, 31)).build())

        val (avg, n) = Repo.categoryAverage(e.category, e.ts)
        if (n >= 5 && avg > 0 && e.amount >= 500_00 && e.amount > avg * 3) {
            val label = Repo.categoryLabel(e.category, Repo.categoryMap())
            nm(c).notify(ID_UNUSUAL, Notification.Builder(c, Notifier.CH_ALERTS).setSmallIcon(R.drawable.ic_notif)
                .setContentTitle("Unusually large: ${Money.format(e.amount, cur)}")
                .setContentText("$label usually costs about ${Money.format(avg, cur)}. Check it's right.")
                .setAutoCancel(true).setContentIntent(open(c, 32)).build())
        }
    }

    /** Bills due tomorrow / today / overdue this month, with a one-tap "Paid" button. */
    fun reminders(c: Context) {
        if (!Perms.canNotify(c)) return
        val today = LocalDate.now(Periods.zone)
        val ym = YearMonth.from(today).toString()
        val cur = Prefs.now.currency
        Repo.reminders().filter { it.active && it.lastPaid != ym }.forEach { r ->
            val due = YearMonth.from(today).atDay(r.day.coerceAtMost(YearMonth.from(today).lengthOfMonth()))
            val days = java.time.temporal.ChronoUnit.DAYS.between(today, due)
            val title = when {
                days == 1L -> "${r.name} is due tomorrow"
                days == 0L -> "${r.name} is due today"
                days < 0 -> "${r.name} was due ${-days} ${if (days == -1L) "day" else "days"} ago"
                else -> return@forEach
            }
            val paid = PendingIntent.getBroadcast(c, 4000 + r.id.toInt(), Intent(c, ReminderActions::class.java).putExtra("id", r.id),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            nm(c).notify(reminderId(r.id), Notification.Builder(c, Notifier.CH_BILLS).setSmallIcon(R.drawable.ic_notif)
                .setContentTitle(title).setContentText("${Money.format(r.amount, cur)} · tap Paid to log it")
                .setContentIntent(open(c, 4500 + r.id.toInt(), "tab" to "plan"))
                .addAction(Notification.Action.Builder(null, "Paid", paid).build()).setAutoCancel(true).build())
        }
    }

    /** A new Rattle version is out: one notification per version; tapping opens About & updates. */
    fun updateReady(c: Context, u: com.dyk.rattle.system.Updater.Info) {
        if (!Perms.canNotify(c)) return
        val sp = c.getSharedPreferences("rattle3", Context.MODE_PRIVATE)
        if (sp.getInt("update_notified", 0) >= u.code) return
        sp.edit().putInt("update_notified", u.code).apply()
        val open = PendingIntent.getActivity(c, 34, Intent(c, MainActivity::class.java).putExtra("sub", "about").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        nm(c).notify(ID_UPDATE, Notification.Builder(c, Notifier.CH_ALERTS).setSmallIcon(R.drawable.ic_notif)
            .setContentTitle("Rattle ${u.name} is available").setContentText(u.notes.ifBlank { "Tap to update. Your data stays as it is." })
            .setStyle(Notification.BigTextStyle().bigText(u.notes.ifBlank { "Tap to update. Your data stays as it is." }))
            .setAutoCancel(true).setContentIntent(open).build())
    }

    fun reportReady(c: Context, ym: YearMonth) {
        if (!Perms.canNotify(c)) return
        nm(c).notify(ID_REPORT, Notification.Builder(c, Notifier.CH_ALERTS).setSmallIcon(R.drawable.ic_notif)
            .setContentTitle("${Periods.monthLabel(ym)} report is ready")
            .setContentText("Spent ${Money.format(Repo.sum(Periods.month(ym)), Prefs.now.currency)}. Tap to open the PDF.")
            .setAutoCancel(true).setContentIntent(open(c, 33, "report" to ym.toString())).build())
    }
}

/** "Paid" on a bill reminder: logs the expense once for this month. */
class ReminderActions : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        val id = i.getLongExtra("id", -1)
        c.getSystemService(NotificationManager::class.java).cancel(Alerts.reminderId(id))
        val p = goAsync()
        bg.launch { try { Repo.reminder(id)?.let { Repo.payReminder(it) } } finally { p.finish() } }
    }
}

/** Typing "120 lunch" into the reply box of Rattle's notification logs it without opening anything. */
class ReplyReceiver : BroadcastReceiver() {
    companion object { const val KEY = "quick_text" }
    override fun onReceive(c: Context, i: Intent) {
        val text = RemoteInput.getResultsFromIntent(i)?.getCharSequence(KEY)?.toString()
        val p = goAsync()
        bg.launch {
            try {
                val q = QuickParse.parse(text)
                val msg = if (q == null) "Couldn't find an amount in \"$text\". Try \"120 lunch\"."
                else {
                    val e = Repo.save(Expense(amount = q.amountPaise, category = q.category ?: "OTHER", walletId = Repo.defaultWalletId(), note = q.note,
                        ts = System.currentTimeMillis(), source = Source.NOTIFICATION))
                    "Logged ${Money.format(e.amount, Prefs.now.currency)}${if (e.note.isNotBlank()) " · ${e.note}" else ""}"
                }
                // refresh the ongoing notification so the reply box clears and shows the result
                c.getSystemService(NotificationManager::class.java).notify(Notifier.ID_SERVICE, Notifier.service(c, msg))
            } finally { p.finish() }
        }
    }
}

/** Home-screen widget: today and month totals, and a one-tap Add button. */
class TotalsWidget : AppWidgetProvider() {
    companion object {
        private var pending: Job? = null
        /** Debounced refresh after data changes. */
        fun refresh(c: Context) {
            pending?.cancel()
            pending = bg.launch { delay(400); update(c) }
        }
        fun update(c: Context) {
            val mgr = AppWidgetManager.getInstance(c)
            val ids = mgr.getAppWidgetIds(ComponentName(c, TotalsWidget::class.java))
            if (ids.isEmpty()) return
            val t = Repo.totals(); val cur = Prefs.now.currency
            val v = RemoteViews(c.packageName, R.layout.widget_totals).apply {
                setTextViewText(R.id.w_today, Money.format(t.today, cur))
                setTextViewText(R.id.w_month, Money.format(t.month, cur))
                setTextViewText(R.id.w_month_label, YearMonth.now(Periods.zone).month.name.lowercase().replaceFirstChar { it.uppercase() })
                if (t.budget > 0) setTextViewText(R.id.w_budget, "${Money.format((t.budget - t.month).coerceAtLeast(0), cur)} left")
                else setTextViewText(R.id.w_budget, "")
                setOnClickPendingIntent(R.id.w_add, PendingIntent.getActivity(c, 61, Notifier.quickEntryIntent(c, "WIDGET"), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
                setOnClickPendingIntent(R.id.w_root, PendingIntent.getActivity(c, 62, Intent(c, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
            }
            mgr.updateAppWidget(ids, v)
        }
    }

    override fun onUpdate(c: Context, mgr: AppWidgetManager, ids: IntArray) {
        Prefs.init(c); Repo.init(c)
        val p = goAsync()
        bg.launch { try { update(c) } finally { p.finish() } }
    }
}

@Suppress("unused") private fun unused(r: Reminder) = r
