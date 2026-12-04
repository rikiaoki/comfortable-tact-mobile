package jp.thers.comfortabletact

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.graphics.Color
import android.widget.RemoteViews

/**
 * 省スペース（2×1）で一番近い締切 1 件を大きくカウントダウン表示するコンパクトウィジェット
 */
class CompactDeadlineWidgetProvider : AppWidgetProvider() {

    companion object {
        fun updateAllWidgets(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val component = ComponentName(context, CompactDeadlineWidgetProvider::class.java)
            val ids = manager.getAppWidgetIds(component)
            if (ids.isEmpty()) return
            for (widgetId in ids) {
                updateWidget(context, manager, widgetId)
            }
        }

        private fun updateWidget(context: Context, manager: AppWidgetManager, widgetId: Int) {
            val views = RemoteViews(context.packageName, R.layout.widget_compact)

            // 右上「↻」ボタンで即時更新
            views.setOnClickPendingIntent(
                R.id.compactRefreshBtn,
                DeadlineWidgetProvider.buildRefreshPendingIntent(context, 70000 + widgetId)
            )

            val nowMs = System.currentTimeMillis()
            val upcoming = DeadlineWidgetProvider.loadUpcomingTasks(context, nowMs)

            if (upcoming.isEmpty()) {
                val safeColor = Color.parseColor("#10B981")
                views.setInt(R.id.compactBar, "setBackgroundColor", safeColor)
                views.setTextViewText(R.id.compactCourse, "TACT 次の締切")
                views.setTextViewText(R.id.compactTitle, "締切前の課題なし 🎉")
                views.setTextViewText(R.id.compactRemain, "未完了 0件")
                views.setTextColor(R.id.compactRemain, safeColor)
                views.setOnClickPendingIntent(
                    R.id.compactRoot,
                    DeadlineWidgetProvider.buildOpenUrlPendingIntent(context, 80000 + widgetId, null)
                )
            } else {
                val first = upcoming.first()
                val diffMs = first.dueMs - nowMs
                val color = DeadlineWidgetProvider.getUrgencyColor(diffMs)
                val courseLabel = if (first.courseTitle.isNotBlank()) first.courseTitle else "TACT 次の締切"
                val remainText = "${DeadlineWidgetProvider.formatRemaining(diffMs)}（全${upcoming.size}件）"

                views.setInt(R.id.compactBar, "setBackgroundColor", color)
                views.setTextViewText(R.id.compactCourse, courseLabel)
                views.setTextViewText(R.id.compactTitle, first.title)
                views.setTextViewText(R.id.compactRemain, remainText)
                views.setTextColor(R.id.compactRemain, color)
                // タップで一番近い締切の科目へ直行
                views.setOnClickPendingIntent(
                    R.id.compactRoot,
                    DeadlineWidgetProvider.buildOpenUrlPendingIntent(context, 80000 + widgetId, first.url)
                )
            }

            manager.updateAppWidget(widgetId, views)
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
