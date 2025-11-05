package com.example.mireproductorconwidgetinteractivo_sag

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.util.Log
import android.widget.RemoteViews
import androidx.core.content.ContextCompat

class MusicWidget : AppWidgetProvider() {

    companion object {
        private const val TAG = "MusicWidget"
    }

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        Log.d(TAG, "onUpdate - Actualizando ${appWidgetIds.size} widgets")
        for (appWidgetId in appWidgetIds) {
            updateAppWidget(context, appWidgetManager, appWidgetId)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        Log.d(TAG, "onReceive - Action: ${intent.action}")

        val serviceAction = when (intent.action) {
            MusicPlayerService.ACTION_PLAY_PAUSE -> MusicPlayerService.ACTION_PLAY_PAUSE
            MusicPlayerService.ACTION_NEXT -> MusicPlayerService.ACTION_NEXT
            MusicPlayerService.ACTION_PREVIOUS -> MusicPlayerService.ACTION_PREVIOUS
            else -> null
        }

        if (serviceAction != null) {
            Log.d(TAG, "Widget: Enviando acción $serviceAction al servicio")
            val serviceIntent = Intent(context, MusicPlayerService::class.java).apply {
                action = serviceAction
            }
            ContextCompat.startForegroundService(context, serviceIntent)
        }
    }

    private fun updateAppWidget(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int
    ) {
        Log.d(TAG, "Actualizando widget ID: $appWidgetId")

        val views = RemoteViews(context.packageName, R.layout.widget_music)
        views.setTextViewText(R.id.tvWidgetTitle, context.getString(R.string.app_name))
        views.setTextViewText(R.id.tvWidgetArtist, context.getString(R.string.no_song_playing))

        val openAppIntent = Intent(context, MainActivity::class.java)
        val openAppPendingIntent = PendingIntent.getActivity(
            context,
            0,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        views.setOnClickPendingIntent(R.id.widgetContainer, openAppPendingIntent)

        views.setOnClickPendingIntent(R.id.btnWidgetPrevious, getPendingSelfIntent(context, MusicPlayerService.ACTION_PREVIOUS, 1))
        views.setOnClickPendingIntent(R.id.btnWidgetPlayPause, getPendingSelfIntent(context, MusicPlayerService.ACTION_PLAY_PAUSE, 2))
        views.setOnClickPendingIntent(R.id.btnWidgetNext, getPendingSelfIntent(context, MusicPlayerService.ACTION_NEXT, 3))

        appWidgetManager.updateAppWidget(appWidgetId, views)
        Log.d(TAG, "Widget $appWidgetId actualizado correctamente")
    }

    private fun getPendingSelfIntent(context: Context, action: String, requestCode: Int): PendingIntent {
        val intent = Intent(context, MusicWidget::class.java).apply {
            this.action = action
        }
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}