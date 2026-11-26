package com.smp.droidready.presentation.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.smp.droidready.MainActivity
import com.smp.droidready.R
import com.smp.droidready.domain.usecase.ObserveProgressUseCase
import com.smp.droidready.domain.usecase.StudyDays
import com.smp.droidready.domain.usecase.Today
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** The study streak on the home screen. Tapping it opens Daily 5. */
@AndroidEntryPoint
class StreakWidgetProvider : AppWidgetProvider() {
    @Inject lateinit var observeProgress: ObserveProgressUseCase

    @Inject lateinit var today: Today

    override fun onReceive(context: Context, intent: Intent) {
        // Hilt injects the fields here.
        super.onReceive(context, intent)
        // A new time or time zone can change which day it is.
        if (intent.action == Intent.ACTION_TIME_CHANGED ||
            intent.action == Intent.ACTION_TIMEZONE_CHANGED
        ) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, javaClass))
            if (ids.isNotEmpty()) onUpdate(context, manager, ids)
        }
    }

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                val streak = StudyDays.streak(observeProgress().first().studyDays, today())
                manager.updateAppWidget(ids, views(context, streak))
            } finally {
                pending.finish()
            }
        }
    }

    private fun views(context: Context, streak: Int): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_streak)
        val title = if (streak == 0) {
            context.getString(R.string.widget_no_streak)
        } else {
            context.resources.getQuantityString(R.plurals.days, streak, streak)
        }
        views.setTextViewText(R.id.widget_streak, title)
        val open = Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            .putExtra(MainActivity.EXTRA_OPEN_DAILY_QUIZ, true)
        views.setOnClickPendingIntent(
            R.id.widget_root,
            // A request code of its own, so it doesn't replace the question widget's.
            PendingIntent.getActivity(
                context, 1, open,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            ),
        )
        return views
    }
}
