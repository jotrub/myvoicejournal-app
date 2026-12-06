package com.myvoicejournal.app

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews

class VoiceRecorderWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        updateRecording(context, false)
    }

    companion object {
        const val ACTION_START_RECORDING = "com.myvoicejournal.app.action.START_RECORDING"

        fun pendingStartIntent(context: Context): PendingIntent =
            PendingIntent.getActivity(
                context,
                0,
                Intent(context, MainActivity::class.java).setAction(ACTION_START_RECORDING),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

        /** Reflects the recording state on every placed widget. */
        fun updateRecording(context: Context, recording: Boolean) {
            val views = RemoteViews(context.packageName, R.layout.widget_record).apply {
                setTextViewText(
                    R.id.widgetText,
                    context.getString(if (recording) R.string.widget_recording else R.string.widget_record)
                )
                setOnClickPendingIntent(R.id.widgetRoot, pendingStartIntent(context))
            }
            AppWidgetManager.getInstance(context)
                .updateAppWidget(ComponentName(context, VoiceRecorderWidgetProvider::class.java), views)
        }
    }
}
