package com.teelee.gridlaunch.widgets

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.os.Bundle

data class WidgetRecord(
    val appWidgetId: Int,
    val providerComponent: String,
    val colSpan: Int,
    val rowSpan: Int,
    val stackGroupId: String? = null,
    val zIndex: Int = 1
)

class AppWidgetHostManager(private val context: Context) {
    private val appWidgetManager = AppWidgetManager.getInstance(context)
    private val appWidgetHost = AppWidgetHost(context, HOST_ID)

    fun startListening() = runCatching { appWidgetHost.startListening() }
    fun stopListening() = runCatching { appWidgetHost.stopListening() }

    fun allocateId(): Int = appWidgetHost.allocateAppWidgetId()
    fun deleteId(widgetId: Int) = appWidgetHost.deleteAppWidgetId(widgetId)

    fun createView(widgetId: Int): AppWidgetHostView? {
        val info = appWidgetManager.getAppWidgetInfo(widgetId) ?: return null
        return appWidgetHost.createView(context, widgetId, info).apply {
            setAppWidget(widgetId, info)
        }
    }

    fun resizeWidget(hostView: AppWidgetHostView, widthDp: Int, heightDp: Int) {
        val options = Bundle().apply {
            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, widthDp)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, widthDp)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, heightDp)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, heightDp)
        }
        hostView.updateAppWidgetOptions(options)
    }

    fun needsRebindAfterRestore(record: WidgetRecord): Boolean {
        val existing = appWidgetManager.getAppWidgetInfo(record.appWidgetId) ?: return true
        val expected = ComponentName.unflattenFromString(record.providerComponent) ?: return true
        return existing.provider != expected
    }

    companion object {
        private const val HOST_ID = 0x474C
    }
}
