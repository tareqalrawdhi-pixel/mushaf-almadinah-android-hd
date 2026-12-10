package alrawdhi.musahafmadina.reminders

import alrawdhi.musahafmadina.MainActivity
import alrawdhi.musahafmadina.R
import alrawdhi.musahafmadina.data.local.PreferencesRepository
import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kotlinx.coroutines.flow.first
import java.util.Calendar
import java.util.concurrent.TimeUnit

class ReminderWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val kind = inputData.getString(KEY_KIND) ?: KIND_DAILY
        val prefs = PreferencesRepository(applicationContext).preferencesFlow.first()

        if (kind == KIND_DAILY && prefs.dailyReminderEnabled) {
            showReminderNotification(
                id = 301,
                title = "وردك اليومي من القرآن الكريم",
                body = "حان موعد قراءة وردك اليومي من مصحف المدينة (الصفحة ${prefs.lastPage}).",
                targetPage = prefs.lastPage
            )
            ReminderScheduler.scheduleDailyReminder(applicationContext, true, prefs.reminderHour, prefs.reminderMinute)
        } else if (kind == KIND_FRIDAY_KAHF && prefs.fridayKahfReminderEnabled) {
            showReminderNotification(
                id = 302,
                title = "نور ما بين الجمعتين",
                body = "لا تنسَ قراءة سورة الكهف اليوم (الصفحة 293).",
                targetPage = 293
            )
            ReminderScheduler.scheduleFridayKahfReminder(applicationContext, true)
        }
        return Result.success()
    }

    private fun showReminderNotification(id: Int, title: String, body: String, targetPage: Int) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(applicationContext, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        val channelId = "daily_wird_channel"
        val manager = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && manager.getNotificationChannel(channelId) == null) {
            manager.createNotificationChannel(
                NotificationChannel(channelId, "تذكير الورد اليومي", NotificationManager.IMPORTANCE_DEFAULT)
            )
        }

        val intent = Intent(applicationContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_TARGET_PAGE, targetPage)
        }
        val pendingIntent = PendingIntent.getActivity(
            applicationContext,
            id,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(applicationContext, channelId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()
        manager.notify(id, notification)
    }

    companion object {
        const val KEY_KIND = "kind"
        const val KIND_DAILY = "daily"
        const val KIND_FRIDAY_KAHF = "friday_kahf"
        const val EXTRA_TARGET_PAGE = "extra_target_page"
    }
}

object ReminderScheduler {
    private const val DAILY_WORK_NAME = "mushaf_daily_wird"
    private const val FRIDAY_WORK_NAME = "mushaf_friday_kahf"

    fun scheduleDailyReminder(context: Context, enabled: Boolean, hour: Int, minute: Int) {
        val wm = WorkManager.getInstance(context)
        if (!enabled) {
            wm.cancelUniqueWork(DAILY_WORK_NAME)
            return
        }
        val now = Calendar.getInstance()
        val next = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (!after(now)) add(Calendar.DAY_OF_YEAR, 1)
        }
        val delayMs = (next.timeInMillis - now.timeInMillis).coerceAtLeast(60_000L)
        val request = OneTimeWorkRequestBuilder<ReminderWorker>()
            .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
            .setInputData(Data.Builder().putString(ReminderWorker.KEY_KIND, ReminderWorker.KIND_DAILY).build())
            .build()
        wm.enqueueUniqueWork(DAILY_WORK_NAME, ExistingWorkPolicy.REPLACE, request)
    }

    fun scheduleFridayKahfReminder(context: Context, enabled: Boolean) {
        val wm = WorkManager.getInstance(context)
        if (!enabled) {
            wm.cancelUniqueWork(FRIDAY_WORK_NAME)
            return
        }
        val now = Calendar.getInstance()
        val nextFriday = Calendar.getInstance().apply {
            set(Calendar.DAY_OF_WEEK, Calendar.FRIDAY)
            set(Calendar.HOUR_OF_DAY, 9)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (!after(now)) add(Calendar.WEEK_OF_YEAR, 1)
        }
        val delayMs = (nextFriday.timeInMillis - now.timeInMillis).coerceAtLeast(60_000L)
        val request = OneTimeWorkRequestBuilder<ReminderWorker>()
            .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
            .setInputData(Data.Builder().putString(ReminderWorker.KEY_KIND, ReminderWorker.KIND_FRIDAY_KAHF).build())
            .build()
        wm.enqueueUniqueWork(FRIDAY_WORK_NAME, ExistingWorkPolicy.REPLACE, request)
    }
}
