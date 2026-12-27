package com.example.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.widget.RemoteViews

abstract class BaseDashboardWidgetProvider : AppWidgetProvider() {
    abstract fun buildViews(context: Context): RemoteViews

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        WidgetSyncScheduler.schedule(context)
    }

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val views = buildViews(context)
        appWidgetIds.forEach { id ->
            appWidgetManager.updateAppWidget(id, views)
        }
        WidgetSyncScheduler.schedule(context)
    }
}

class ClockWidgetProvider : BaseDashboardWidgetProvider() {
    override fun buildViews(context: Context): RemoteViews = WidgetSnapshotStore.buildClockViews(context)
}

class TimelineWidgetProvider : BaseDashboardWidgetProvider() {
    override fun buildViews(context: Context): RemoteViews = WidgetSnapshotStore.buildTimelineViews(context)
}

class TimetableWidgetProvider : BaseDashboardWidgetProvider() {
    override fun buildViews(context: Context): RemoteViews = WidgetSnapshotStore.buildTimetableViews(context)
}

class TasksWidgetProvider : BaseDashboardWidgetProvider() {
    override fun buildViews(context: Context): RemoteViews = WidgetSnapshotStore.buildTasksViews(context)
}

class ActivityTodayWidgetProvider : BaseDashboardWidgetProvider() {
    override fun buildViews(context: Context): RemoteViews = WidgetSnapshotStore.buildActivityTodayViews(context)
}

class WeeklyStepsWidgetProvider : BaseDashboardWidgetProvider() {
    override fun buildViews(context: Context): RemoteViews = WidgetSnapshotStore.buildWeeklyStepsViews(context)
}

class SleepWidgetProvider : BaseDashboardWidgetProvider() {
    override fun buildViews(context: Context): RemoteViews = WidgetSnapshotStore.buildSleepViews(context)
}

class NewsWidgetProvider : BaseDashboardWidgetProvider() {
    override fun buildViews(context: Context): RemoteViews = WidgetSnapshotStore.buildNewsViews(context)
}

class WeatherWidgetProvider : BaseDashboardWidgetProvider() {
    override fun buildViews(context: Context): RemoteViews = WidgetSnapshotStore.buildWeatherViews(context)
}
