package com.octosync.mindtracker

import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import com.octosync.mindtracker.widget.MoodGlanceWidget

/** Home screen widget receiver. The class name is kept from v1 so already-placed widgets keep working. */
class MoodWidget : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = MoodGlanceWidget()
}
