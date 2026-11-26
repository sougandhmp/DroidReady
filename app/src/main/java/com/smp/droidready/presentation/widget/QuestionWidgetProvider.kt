package com.smp.droidready.presentation.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import com.smp.droidready.MainActivity
import com.smp.droidready.R
import com.smp.droidready.core.markdown.InlineParser
import com.smp.droidready.domain.model.Question
import com.smp.droidready.domain.repository.WidgetUpdater
import com.smp.droidready.domain.usecase.ObserveContentUseCase
import com.smp.droidready.domain.usecase.QuestionOfTheDayUseCase
import com.smp.droidready.domain.usecase.Today
import dagger.hilt.android.AndroidEntryPoint
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** The "Question of the day" home screen widget. */
@AndroidEntryPoint
class QuestionWidgetProvider : AppWidgetProvider() {
    @Inject lateinit var observeContent: ObserveContentUseCase

    @Inject lateinit var questionOfTheDay: QuestionOfTheDayUseCase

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
        // Reading the database outlives this call, so keep the receiver alive for it.
        val pending = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                val content = observeContent().first()
                val question = questionOfTheDay(content.questions, today())
                val topic = content.topic(question?.topicId)?.title
                manager.updateAppWidget(ids, views(context, question, topic))
            } finally {
                pending.finish()
            }
        }
    }

    private fun views(context: Context, question: Question?, topic: String?): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_question)
        views.setTextViewText(R.id.widget_topic, topic.orEmpty())
        views.setTextViewText(
            R.id.widget_question,
            question?.let { InlineParser.plainText(it.text) }
                ?: context.getString(R.string.widget_empty),
        )
        views.setViewVisibility(
            R.id.widget_topic, if (topic.isNullOrBlank()) View.GONE else View.VISIBLE,
        )
        val open = Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        question?.let { open.putExtra(MainActivity.EXTRA_QUESTION_ID, it.id) }
        views.setOnClickPendingIntent(
            R.id.widget_root,
            PendingIntent.getActivity(
                context, 0, open,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            ),
        )
        return views
    }
}

class AppWidgetUpdater @Inject constructor(
    @param:ApplicationContext private val context: Context,
) : WidgetUpdater {
    override fun refresh() {
        val manager = AppWidgetManager.getInstance(context) ?: return
        listOf(QuestionWidgetProvider::class.java, StreakWidgetProvider::class.java).forEach {
            val component = ComponentName(context, it)
            val ids = manager.getAppWidgetIds(component)
            if (ids.isNotEmpty()) {
                context.sendBroadcast(
                    Intent(AppWidgetManager.ACTION_APPWIDGET_UPDATE)
                        .setComponent(component)
                        .putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
                )
            }
        }
    }
}
