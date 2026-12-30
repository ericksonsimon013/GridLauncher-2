package com.teelee.gridlaunch.data

import org.json.JSONArray
import org.json.JSONObject

object BackupManager {
    private const val SCHEMA_VERSION = 2
    const val WIDGET_REBIND_NOTE =
        "Third-party AppWidgetHost bindings store provider component names and dimensions only; re-bind on a new device."

    fun buildHeader(config: JSONObject): String = JSONObject().apply {
        put("app", "GridLaunch")
        put("vendor", "Teelee Interactives")
        put("schemaVersion", SCHEMA_VERSION)
        put("widgetRebindNote", WIDGET_REBIND_NOTE)
        put("config", config)
    }.toString(2)

    fun parseWidgetComponents(config: JSONObject): List<String> {
        val arr = config.optJSONArray("widgets") ?: JSONArray()
        return List(arr.length()) { idx ->
            arr.getJSONObject(idx).optString("providerComponent")
        }.filter { it.isNotBlank() }
    }
}
