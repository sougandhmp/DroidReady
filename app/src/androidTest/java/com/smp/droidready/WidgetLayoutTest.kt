package com.smp.droidready

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.view.View.MeasureSpec
import android.widget.FrameLayout
import android.widget.RemoteViews
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** A widget layout with a view that home screens can't show only fails when inflated. */
@RunWith(AndroidJUnit4::class)
class WidgetLayoutTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    private fun render(views: RemoteViews, widthDp: Int, heightDp: Int, name: String): View {
        lateinit var widget: View
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            widget = views.apply(context, FrameLayout(context))
            val density = context.resources.displayMetrics.density
            val width = (widthDp * density).toInt()
            val height = (heightDp * density).toInt()
            widget.measure(
                MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY),
            )
            widget.layout(0, 0, width, height)
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            widget.draw(Canvas(bitmap))
            // Kept so that the look can be checked by eye.
            File(context.cacheDir, "$name.png").outputStream().use {
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
            }
        }
        return widget
    }

    @Test
    fun questionWidgetInflates() {
        val views = RemoteViews(context.packageName, R.layout.widget_question)
        views.setTextViewText(R.id.widget_topic, "Jetpack Compose")
        views.setTextViewText(R.id.widget_question, "How do you collect a Flow safely in Compose?")
        val widget = render(views, 330, 150, "widget_question")
        assertEquals(
            "Jetpack Compose",
            widget.findViewById<TextView>(R.id.widget_topic).text.toString(),
        )
    }

    @Test
    fun streakWidgetInflates() {
        val views = RemoteViews(context.packageName, R.layout.widget_streak)
        views.setTextViewText(R.id.widget_streak, "6 days")
        val widget = render(views, 150, 150, "widget_streak")
        assertEquals("6 days", widget.findViewById<TextView>(R.id.widget_streak).text.toString())
    }
}
