package com.example.mireproductorconwidgetinteractivo_sag

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Binder
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.Log
import android.widget.RemoteViews
import androidx.core.app.NotificationCompat
import androidx.media.app.NotificationCompat as MediaNotificationCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession

class MusicPlayerService : Service() {

    private lateinit var exoPlayer: ExoPlayer
    private val binder = MusicBinder()
    var currentSong: Song? = null
    private var playlist: List<Song> = emptyList()
    private var currentPlaylistIndex: Int = -1
    private var mediaSession: MediaSession? = null
    private var onProgressListener: ((Long, Long) -> Unit)? = null
    private var onCompletionListener: (() -> Unit)? = null
    private var onSongChangedListener: ((Song) -> Unit)? = null
    private var onPlayPauseChangedListener: ((Boolean) -> Unit)? = null

    private val handler = Handler(Looper.getMainLooper())
    private val progressRunnable = object : Runnable {
        override fun run() {
            if (exoPlayer.isPlaying) {
                onProgressListener?.invoke(exoPlayer.currentPosition, exoPlayer.duration)
                handler.postDelayed(this, 500)
            }
        }
    }

    companion object {
        private const val TAG = "MusicPlayerService"
        private const val NOTIFICATION_ID = 1
        private const val CHANNEL_ID = "music_player_channel"

        const val ACTION_PLAY_PAUSE = "com.example.mireproductorconwidgetinteractivo_sag.ACTION_PLAY_PAUSE"
        const val ACTION_STOP = "com.example.mireproductorconwidgetinteractivo_sag.ACTION_STOP"
        const val ACTION_NEXT = "com.example.mireproductorconwidgetinteractivo_sag.ACTION_NEXT"
        const val ACTION_PREVIOUS = "com.example.mireproductorconwidgetinteractivo_sag.ACTION_PREVIOUS"
    }

    inner class MusicBinder : Binder() {
        fun getService(): MusicPlayerService = this@MusicPlayerService
    }

    override fun onCreate() {
        super.onCreate()
        Log.d(TAG, "onCreate - Inicializando servicio")

        exoPlayer = ExoPlayer.Builder(this).build()
        mediaSession = MediaSession.Builder(this, exoPlayer).build()

        exoPlayer.addListener(object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED) {
                    Log.d(TAG, "Reproducción finalizada")
                    onCompletionListener?.invoke()
                    if (exoPlayer.repeatMode == Player.REPEAT_MODE_OFF) {
                        playNext(true)
                    }
                }
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                Log.d(TAG, "Estado de reproducción cambiado: $isPlaying")
                updateWidget(isPlaying)
                updateNotification(isPlaying)
                onPlayPauseChangedListener?.invoke(isPlaying)
            }
        })

        createNotificationChannel()
    }

    override fun onBind(intent: Intent?): IBinder {
        Log.d(TAG, "onBind")
        return binder
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        Log.d(TAG, "onStartCommand - Action: ${intent?.action}")

        when (intent?.action) {
            ACTION_PLAY_PAUSE -> if (isPlaying()) pause() else resume()
            ACTION_STOP -> {
                stop()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
            ACTION_NEXT -> playNext(false)
            ACTION_PREVIOUS -> playPrevious()
        }

        return START_STICKY
    }

    fun setPlaylist(songs: List<Song>) {
        this.playlist = songs
    }

    fun playSong(song: Song) {
        Log.d(TAG, "Reproduciendo: ${song.title}")
        currentSong = song
        currentPlaylistIndex = playlist.indexOfFirst { it.id == song.id }

        try {
            val uri = Uri.parse("android.resource://${packageName}/${song.resourceId}")
            val mediaItem = MediaItem.fromUri(uri)
            val metadata = MediaMetadata.Builder()
                .setTitle(song.title)
                .setArtist(song.artist)
                .setAlbumTitle(song.album)
                .build()
            val mediaItemWithMetadata = mediaItem.buildUpon()
                .setMediaMetadata(metadata)
                .build()

            exoPlayer.setMediaItem(mediaItemWithMetadata)
            exoPlayer.prepare()
            exoPlayer.play()

            handler.post(progressRunnable)
            startForeground(NOTIFICATION_ID, createNotification(true))
            updateWidget(true)
            onSongChangedListener?.invoke(song)

            Log.d(TAG, "Canción iniciada correctamente")
        } catch (e: Exception) {
            Log.e(TAG, "Error al reproducir canción: ${e.message}", e)
        }
    }

    fun playNext(fromCompletion: Boolean = false) {
        if (playlist.isEmpty()) return
        if (exoPlayer.repeatMode == Player.REPEAT_MODE_ONE && fromCompletion) {
            exoPlayer.seekTo(0); exoPlayer.play(); return
        }
        currentPlaylistIndex = if (currentPlaylistIndex + 1 >= playlist.size) 0 else currentPlaylistIndex + 1
        playSong(playlist[currentPlaylistIndex])
    }

    fun playPrevious() {
        if (playlist.isEmpty()) return
        if (exoPlayer.currentPosition > 3000) {
            exoPlayer.seekTo(0)
        } else {
            currentPlaylistIndex = if (currentPlaylistIndex - 1 < 0) playlist.size - 1 else currentPlaylistIndex - 1
            playSong(playlist[currentPlaylistIndex])
        }
    }

    fun toggleShuffle() {
        exoPlayer.shuffleModeEnabled = !exoPlayer.shuffleModeEnabled
        Log.d(TAG, "Shuffle mode: ${exoPlayer.shuffleModeEnabled}")
    }

    fun toggleRepeat() {
        exoPlayer.repeatMode = when (exoPlayer.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
        Log.d(TAG, "Repeat mode: ${exoPlayer.repeatMode}")
    }

    fun isShuffleEnabled(): Boolean = exoPlayer.shuffleModeEnabled
    fun isRepeatEnabled(): Boolean = exoPlayer.repeatMode != Player.REPEAT_MODE_OFF

    fun pause() {
        Log.d(TAG, "Pausando reproducción")
        exoPlayer.pause()
        handler.removeCallbacks(progressRunnable)
    }

    fun resume() {
        Log.d(TAG, "Reanudando reproducción")
        if (currentSong != null) {
            exoPlayer.play()
            handler.post(progressRunnable)
        }
    }

    fun stop() {
        Log.d(TAG, "Deteniendo reproducción")
        exoPlayer.stop()
        handler.removeCallbacks(progressRunnable)
        currentSong = null
        updateWidget(false)
    }

    fun seekTo(position: Long) {
        exoPlayer.seekTo(position)
    }

    fun isPlaying(): Boolean = exoPlayer.isPlaying

    fun setOnProgressListener(listener: (Long, Long) -> Unit) {
        onProgressListener = listener
    }

    fun setOnCompletionListener(listener: () -> Unit) {
        onCompletionListener = listener
    }

    fun setOnSongChangedListener(listener: (Song) -> Unit) {
        onSongChangedListener = listener
    }

    fun setOnPlayPauseChangedListener(listener: (Boolean) -> Unit) {
        onPlayPauseChangedListener = listener
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.notification_channel_description)
            }
            val notificationManager = getSystemService(NotificationManager::class.java)
            notificationManager.createNotificationChannel(channel)
            Log.d(TAG, "Canal de notificación creado")
        }
    }

    private fun createNotification(isPlaying: Boolean = true): Notification {
        val intent = Intent(this, PlayerActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
            currentSong?.let {
                putExtra("SONG", it)
                putParcelableArrayListExtra("PLAYLIST", ArrayList(playlist))
            }
        }
        val pendingIntent = PendingIntent.getActivity(
            this, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val largeIcon = currentSong?.albumArt?.let {
            BitmapFactory.decodeByteArray(it, 0, it.size)
        } ?: BitmapFactory.decodeResource(resources, R.drawable.ic_music_note_placeholder)
        val playPauseIcon = if (isPlaying) R.drawable.ic_pause else R.drawable.ic_play
        val playPauseActionTitle = if (isPlaying) "Pausar" else "Reproducir"
        val prevPendingIntent = getPendingServiceIntent(ACTION_PREVIOUS, 1)
        val playPausePendingIntent = getPendingServiceIntent(ACTION_PLAY_PAUSE, 2)
        val nextPendingIntent = getPendingServiceIntent(ACTION_NEXT, 3)

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(currentSong?.title ?: "Reproduciendo")
            .setContentText(currentSong?.artist ?: "")
            .setSmallIcon(R.drawable.ic_music_note_placeholder)
            .setLargeIcon(largeIcon)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .addAction(R.drawable.ic_previous, "Anterior", prevPendingIntent)
            .addAction(playPauseIcon, playPauseActionTitle, playPausePendingIntent)
            .addAction(R.drawable.ic_next, "Siguiente", nextPendingIntent)
            .setStyle(
                MediaNotificationCompat.MediaStyle()
                    .setShowActionsInCompactView(0, 1, 2)
                    .setMediaSession(mediaSession?.sessionCompatToken)
            )
            .build()
    }

    private fun updateNotification(isPlaying: Boolean) {
        val notificationManager = getSystemService(NotificationManager::class.java)
        val notification = createNotification(isPlaying)
        notificationManager.notify(NOTIFICATION_ID, notification)
    }

    private fun updateWidget(isPlaying: Boolean) {
        Log.d(TAG, "Actualizando widget - isPlaying: $isPlaying")
        try {
            val appWidgetManager = AppWidgetManager.getInstance(this)
            val componentName = ComponentName(this, MusicWidget::class.java)
            val appWidgetIds = appWidgetManager.getAppWidgetIds(componentName)
            for (appWidgetId in appWidgetIds) {
                val views = RemoteViews(packageName, R.layout.widget_music)
                views.setTextViewText(
                    R.id.tvWidgetTitle,
                    currentSong?.title ?: getString(R.string.no_song_playing)
                )
                views.setTextViewText(R.id.tvWidgetArtist, currentSong?.artist ?: "")
                val playPauseIcon = if (isPlaying) R.drawable.ic_pause_widget else R.drawable.ic_play_widget
                views.setImageViewResource(R.id.btnWidgetPlayPause, playPauseIcon)
                views.setOnClickPendingIntent(R.id.btnWidgetPrevious, getPendingServiceIntent(ACTION_PREVIOUS, 1))
                views.setOnClickPendingIntent(R.id.btnWidgetPlayPause, getPendingServiceIntent(ACTION_PLAY_PAUSE, 2))
                views.setOnClickPendingIntent(R.id.btnWidgetNext, getPendingServiceIntent(ACTION_NEXT, 3))
                val openAppIntent = Intent(this, MainActivity::class.java)
                val openAppPendingIntent = PendingIntent.getActivity(
                    this, 0, openAppIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                views.setOnClickPendingIntent(R.id.widgetContainer, openAppPendingIntent)
                appWidgetManager.updateAppWidget(appWidgetId, views)
            }
            Log.d(TAG, "Widget actualizado correctamente - ${appWidgetIds.size} instancias")
        } catch (e: Exception) {
            Log.e(TAG, "Error al actualizar widget: ${e.message}", e)
        }
    }

    private fun getPendingServiceIntent(action: String, requestCode: Int): PendingIntent {
        val intent = Intent(this, MusicPlayerService::class.java).apply {
            this.action = action
        }
        return PendingIntent.getService(
            this, requestCode, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    override fun onDestroy() {
        super.onDestroy()
        Log.d(TAG, "onDestroy - Liberando recursos")
        handler.removeCallbacks(progressRunnable)
        mediaSession?.release()
        exoPlayer.release()
    }
}