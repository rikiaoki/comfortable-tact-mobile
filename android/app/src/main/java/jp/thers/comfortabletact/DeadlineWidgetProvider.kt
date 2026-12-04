package jp.thers.comfortabletact

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.view.View
import android.widget.RemoteViews
import android.widget.Toast
import androidx.work.Constraints
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import org.json.JSONArray

/**
 * ホーム画面に直近の未完了課題・小テスト（最大 5 件）と残り時間を表示するウィジェット
 * - 各課題行タップで該当科目ページへ直行
 * - 右上「↻」ボタンで裏から即時同期
 */
class DeadlineWidgetProvider : AppWidgetProvider() {

    data class WidgetTask(
        val courseTitle: String,
        val title: String,
        val dueMs: Long,
        val url: String
    )

    companion object {
        const val ACTION_MANUAL_REFRESH = "jp.thers.comfortabletact.ACTION_WIDGET_REFRESH"
        private const val PREFS_NAME = "ctm_widget_prefs"
        private const val KEY_PENDING_JSON = "pending_tasks_json"

        private val ROW_IDS = intArrayOf(R.id.row1, R.id.row2, R.id.row3, R.id.row4, R.id.row5)
        private val BAR_IDS = intArrayOf(R.id.bar1, R.id.bar2, R.id.bar3, R.id.bar4, R.id.bar5)
        private val TITLE_IDS = intArrayOf(R.id.title1, R.id.title2, R.id.title3, R.id.title4, R.id.title5)
        private val REMAIN_IDS = intArrayOf(R.id.remain1, R.id.remain2, R.id.remain3, R.id.remain4, R.id.remain5)

        fun saveTasksAndRefresh(context: Context, tasksJson: String) {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_PENDING_JSON, tasksJson)
                .apply()
            updateAllWidgets(context)
            CompactDeadlineWidgetProvider.updateAllWidgets(context)
        }

        fun updateAllWidgets(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val component = ComponentName(context, DeadlineWidgetProvider::class.java)
            val ids = manager.getAppWidgetIds(component)
            if (ids.isEmpty()) return
            for (widgetId in ids) {
                updateWidget(context, manager, widgetId)
            }
        }

        fun triggerManualRefresh(context: Context) {
            Toast.makeText(context, "TACT の最新課題を確認中...", Toast.LENGTH_SHORT).show()
            // まず残り時間表示だけ即座に再計算
            updateAllWidgets(context)
            CompactDeadlineWidgetProvider.updateAllWidgets(context)

            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val request = OneTimeWorkRequestBuilder<BackgroundSyncWorker>()
                .setConstraints(constraints)
                .build()
            WorkManager.getInstance(context).enqueue(request)
        }

        fun loadUpcomingTasks(context: Context, nowMs: Long): List<WidgetTask> {
            val rawJson = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getString(KEY_PENDING_JSON, "[]") ?: "[]"

            val upcoming = mutableListOf<WidgetTask>()
            try {
                val arr = JSONArray(rawJson)
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val dueMs = obj.optLong("dueMs", 0L)
                    if (dueMs <= nowMs) continue
                    upcoming.add(
                        WidgetTask(
                            courseTitle = obj.optString("courseTitle", ""),
                            title = obj.optString("title", "無題"),
                            dueMs = dueMs,
                            url = obj.optString("url", "")
                        )
                    )
                }
            } catch (_: Exception) {
            }
            upcoming.sortBy { it.dueMs }
            return upcoming
        }

        fun buildOpenUrlPendingIntent(context: Context, requestCode: Int, targetUrl: String?): PendingIntent {
            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                if (!targetUrl.isNullOrBlank()) {
                    putExtra(MainActivity.EXTRA_TARGET_URL, targetUrl)
                }
            }
            return PendingIntent.getActivity(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        fun buildRefreshPendingIntent(context: Context, requestCode: Int): PendingIntent {
            val intent = Intent(context, DeadlineWidgetProvider::class.java).apply {
                action = ACTION_MANUAL_REFRESH
            }
            return PendingIntent.getBroadcast(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        private fun updateWidget(context: Context, manager: AppWidgetManager, widgetId: Int) {
            val views = RemoteViews(context.packageName, R.layout.widget_deadlines)

            // ヘッダーや空表示のタップで TACT トップを開く
            views.setOnClickPendingIntent(
                R.id.widgetRoot,
                buildOpenUrlPendingIntent(context, widgetId * 100, null)
            )
            // 右上の「↻」ボタンで即時更新
            views.setOnClickPendingIntent(
                R.id.widgetRefreshBtn,
                buildRefreshPendingIntent(context, widgetId * 100 + 99)
            )

            val nowMs = System.currentTimeMillis()
            val upcoming = loadUpcomingTasks(context, nowMs)
            views.setTextViewText(R.id.widgetCount, "未完了 ${upcoming.size}件")

            if (upcoming.isEmpty()) {
                views.setViewVisibility(R.id.widgetEmpty, View.VISIBLE)
                for (i in ROW_IDS.indices) {
                    views.setViewVisibility(ROW_IDS[i], View.GONE)
                }
            } else {
                views.setViewVisibility(R.id.widgetEmpty, View.GONE)
                for (i in ROW_IDS.indices) {
                    if (i < upcoming.size) {
                        val item = upcoming[i]
                        val diffMs = item.dueMs - nowMs
                        val color = getUrgencyColor(diffMs)
                        val shortCourse =
                            if (item.courseTitle.length > 10) item.courseTitle.take(10) + "…" else item.courseTitle
                        val label = if (shortCourse.isNotEmpty()) "[$shortCourse] ${item.title}" else item.title

                        views.setViewVisibility(ROW_IDS[i], View.VISIBLE)
                        views.setInt(BAR_IDS[i], "setBackgroundColor", color)
                        views.setTextViewText(TITLE_IDS[i], label)
                        views.setTextViewText(REMAIN_IDS[i], formatRemaining(diffMs))
                        views.setTextColor(REMAIN_IDS[i], color)
                        // 各行タップで該当科目へ直行
                        views.setOnClickPendingIntent(
                            ROW_IDS[i],
                            buildOpenUrlPendingIntent(context, widgetId * 100 + i + 1, item.url)
                        )
                    } else {
                        views.setViewVisibility(ROW_IDS[i], View.GONE)
                    }
                }
            }

            manager.updateAppWidget(widgetId, views)
        }

        fun getUrgencyColor(diffMs: Long): Int {
            val dayMs = 24L * 60 * 60 * 1000
            return when {
                diffMs <= dayMs -> Color.parseColor("#EF4444")
                diffMs <= 5 * dayMs -> Color.parseColor("#F97316")
                diffMs <= 14 * dayMs -> Color.parseColor("#22C55E")
                else -> Color.parseColor("#3B82F6")
            }
        }

        fun formatRemaining(diffMs: Long): String {
            val minutes = (diffMs / 60_000L).coerceAtLeast(1L)
            if (minutes < 60) return "あと${minutes}分"
            val hours = minutes / 60
            if (hours < 24) return "あと${hours}時間"
            val days = hours / 24
            return "あと${days}日"
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_MANUAL_REFRESH) {
            triggerManualRefresh(context)
        }
    }

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        for (id in appWidgetIds) {
            updateWidget(context, appWidgetManager, id)
        }
    }
}
