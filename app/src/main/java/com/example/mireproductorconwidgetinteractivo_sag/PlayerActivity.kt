package com.example.mireproductorconwidgetinteractivo_sag

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.util.Log
import android.widget.SeekBar
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.bumptech.glide.Glide
import com.example.mireproductorconwidgetinteractivo_sag.databinding.ActivityPlayerBinding

class PlayerActivity : AppCompatActivity() {

    private lateinit var binding: ActivityPlayerBinding
    private var musicService: MusicPlayerService? = null
    private var isBound = false
    private lateinit var currentSong: Song
    private var playlist: ArrayList<Song> = ArrayList()

    companion object {
        private const val TAG = "PlayerActivity"
    }

    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            Log.d(TAG, "Servicio conectado")
            val binder = service as MusicPlayerService.MusicBinder
            musicService = binder.getService()
            isBound = true

            musicService?.setPlaylist(playlist)
            musicService?.let {
                val serviceSong = it.currentSong

                // Si el servicio ya está reproduciendo la canción correcta, no la reinicies
                if (serviceSong == null || serviceSong.id != currentSong.id) {
                    it.playSong(currentSong)
                } else {
                    // Si ya es la canción correcta, solo sincroniza la UI
                    updateUIForSong(serviceSong)
                }

                setupServiceListeners()
                updatePlayPauseButtonFromServiceState()
                updateShuffleRepeatButtons()
            }
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            Log.d(TAG, "Servicio desconectado")
            isBound = false
            musicService = null
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityPlayerBinding.inflate(layoutInflater)
        setContentView(binding.root)

        Log.d(TAG, "onCreate")

        currentSong = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra("SONG", Song::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra("SONG")
        } ?: run {
            Log.e(TAG, "No se recibió canción en el Intent")
            finish()
            return
        }

        playlist = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableArrayListExtra("PLAYLIST", Song::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableArrayListExtra("PLAYLIST")
        } ?: ArrayList()

        Log.d(TAG, "Canción recibida: ${currentSong.title}")

        setupUI()
        setupControls()
        bindMusicService()
    }

    private fun setupUI() {
        binding.apply {
            tvPlayerTitle.text = currentSong.title
            tvPlayerArtist.text = currentSong.artist
            tvPlayerAlbum.text = currentSong.album
            tvDurationTotal.text = currentSong.getDurationFormatted()

            Glide.with(this@PlayerActivity)
                .load(currentSong.albumArt)
                .placeholder(R.drawable.ic_music_note_placeholder)
                .error(R.drawable.ic_music_note_placeholder)
                .into(ivPlayerAlbumArt)

            seekBar.max = (currentSong.duration / 1000).toInt()
            seekBar.progress = 0
            tvDurationCurrent.text = "00:00"
        }
        Log.d(TAG, "UI configurada")
    }

    private fun updateUIForSong(song: Song) {
        currentSong = song
        binding.apply {
            tvPlayerTitle.text = song.title
            tvPlayerArtist.text = song.artist
            tvPlayerAlbum.text = song.album
            tvDurationTotal.text = song.getDurationFormatted()
            seekBar.max = (song.duration / 1000).toInt()

            Glide.with(this@PlayerActivity)
                .load(song.albumArt)
                .placeholder(R.drawable.ic_music_note_placeholder)
                .error(R.drawable.ic_music_note_placeholder)
                .into(ivPlayerAlbumArt)
        }
        updatePlayPauseButtonFromServiceState()
    }

    private fun setupControls() {
        binding.apply {
            btnPlayPause.setOnClickListener {
                musicService?.let {
                    if (it.isPlaying()) it.pause() else it.resume()
                }
            }

            btnNext.setOnClickListener { musicService?.playNext() }
            btnPrevious.setOnClickListener { musicService?.playPrevious() }

            btnShuffle.setOnClickListener {
                musicService?.toggleShuffle()
                updateShuffleRepeatButtons()
            }

            btnRepeat.setOnClickListener {
                musicService?.toggleRepeat()
                updateShuffleRepeatButtons()
            }

            seekBar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                    if (fromUser) {
                        musicService?.seekTo(progress * 1000L)
                    }
                }
                override fun onStartTrackingTouch(seekBar: SeekBar?) {}
                override fun onStopTrackingTouch(seekBar: SeekBar?) {}
            })
        }
        Log.d(TAG, "Controles configurados")
    }

    private fun setupServiceListeners() {
        musicService?.setOnProgressListener { position, duration ->
            runOnUiThread {
                binding.seekBar.progress = (position / 1000).toInt()
                binding.tvDurationCurrent.text = formatDuration(position)
            }
        }

        musicService?.setOnCompletionListener {
            runOnUiThread {
                Log.d(TAG, "Reproducción completada")
                binding.seekBar.progress = 0
                binding.tvDurationCurrent.text = "00:00"
            }
        }

        musicService?.setOnSongChangedListener { newSong ->
            runOnUiThread {
                updateUIForSong(newSong)
            }
        }

        musicService?.setOnPlayPauseChangedListener { isPlaying ->
            runOnUiThread {
                updatePlayPauseIcon(isPlaying)
            }
        }

        Log.d(TAG, "Listeners del servicio configurados")
    }

    private fun updatePlayPauseButtonFromServiceState() {
        musicService?.let { service ->
            updatePlayPauseIcon(service.isPlaying())
        }
    }

    private fun updatePlayPauseIcon(isPlaying: Boolean) {
        val icon = if (isPlaying) R.drawable.ic_pause else R.drawable.ic_play
        binding.btnPlayPause.setImageResource(icon)
    }

    private fun updateShuffleRepeatButtons() {
        musicService?.let { service ->
            val green = ContextCompat.getColor(this, R.color.primary)
            val darkGreen = ContextCompat.getColor(this, R.color.text_secondary)

            binding.btnShuffle.setColorFilter(if (service.isShuffleEnabled()) green else darkGreen)
            binding.btnRepeat.setColorFilter(if (service.isRepeatEnabled()) green else darkGreen)
        }
    }

    private fun bindMusicService() {
        Log.d(TAG, "Vinculando con el servicio")
        val intent = Intent(this, MusicPlayerService::class.java)

        ContextCompat.startForegroundService(this, intent)

        bindService(intent, serviceConnection, Context.BIND_AUTO_CREATE)
    }

    private fun formatDuration(millis: Long): String {
        val minutes = (millis / 1000) / 60
        val seconds = (millis / 1000) % 60
        return String.format("%02d:%02d", minutes, seconds)
    }

    override fun onSupportNavigateUp(): Boolean {
        Log.d(TAG, "Navegando hacia atrás")
        onBackPressedDispatcher.onBackPressed()
        return true
    }

    override fun onResume() {
        super.onResume()
        Log.d(TAG, "onResume")
        if (isBound) {
            musicService?.currentSong?.let { updateUIForSong(it) }
            updatePlayPauseButtonFromServiceState()
            updateShuffleRepeatButtons()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        Log.d(TAG, "onDestroy")
        if (isBound) {
            unbindService(serviceConnection)
            isBound = false
        }
    }
}