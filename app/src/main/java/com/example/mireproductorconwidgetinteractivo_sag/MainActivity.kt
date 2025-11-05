package com.example.mireproductorconwidgetinteractivo_sag

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.media.MediaMetadataRetriever
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.mireproductorconwidgetinteractivo_sag.databinding.ActivityMainBinding
import java.io.File
import java.io.FileOutputStream

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var songAdapter: SongAdapter
    private val songList = mutableListOf<Song>()

    companion object {
        private const val TAG = "MainActivity"
    }

    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            Toast.makeText(this, "Permiso de notificaciones concedido", Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(this, "Permiso de notificaciones denegado", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        requestNotificationPermission()
        loadSongsFromRaw()
        setupRecyclerView()
    }

    private fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            when {
                ContextCompat.checkSelfPermission(
                    this,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED -> {
                    Log.d(TAG, "Permiso de notificaciones ya concedido")
                }
                else -> {
                    requestPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }
        }
    }

    private fun loadSongsFromRaw() {
        songList.clear()

        try {
            val rawClass = R.raw::class.java
            val fields = rawClass.fields
            Log.d(TAG, "Buscando archivos MP3 en res/raw/...")
            var songId = 1

            for (field in fields) {
                try {
                    val resourceId = field.getInt(null)
                    val resourceName = field.name

                    if (resourceName.startsWith("keep", ignoreCase = true)) {
                        continue
                    }

                    val metadata = extractMetadata(resourceId, resourceName)

                    val song = Song(
                        id = songId++,
                        title = metadata.title ?: formatResourceName(resourceName),
                        artist = metadata.artist ?: "Artista Desconocido",
                        album = metadata.album ?: "Álbum Desconocido",
                        duration = metadata.duration,
                        resourceId = resourceId,
                        albumArt = metadata.albumArt
                    )

                    songList.add(song)
                    Log.d(TAG, "Canción agregada: ${song.title} - ${song.artist}")

                } catch (e: Exception) {
                    Log.e(TAG, "Error al procesar recurso: ${e.message}")
                }
            }

            songList.sortBy { it.title }
            Log.d(TAG, "Total de canciones encontradas: ${songList.size}")

            if (songList.isEmpty()) {
                Toast.makeText(
                    this,
                    "No se encontraron archivos de audio en res/raw/",
                    Toast.LENGTH_LONG
                ).show()
            }

        } catch (e: Exception) {
            Log.e(TAG, "Error al cargar canciones: ${e.message}", e)
            Toast.makeText(
                this,
                "Error al cargar canciones: ${e.message}",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    private fun formatResourceName(resourceName: String): String {
        return resourceName
            .replace("_", " ")
            .split(" ")
            .joinToString(" ") { word ->
                word.replaceFirstChar {
                    if (it.isLowerCase()) it.titlecase() else it.toString()
                }
            }
    }

    private fun extractMetadata(resourceId: Int, resourceName: String): SongMetadata {
        var title: String? = null
        var artist: String? = null
        var album: String? = null
        var duration: Long = 0
        var albumArt: ByteArray? = null

        val retriever = MediaMetadataRetriever()
        var tempFile: File? = null

        try {
            tempFile = File(cacheDir, "temp_${resourceName}.mp3")

            resources.openRawResource(resourceId).use { inputStream ->
                FileOutputStream(tempFile).use { outputStream ->
                    inputStream.copyTo(outputStream)
                }
            }

            retriever.setDataSource(tempFile.absolutePath)

            title = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
            artist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
            album = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)
            val durationStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
            duration = durationStr?.toLongOrNull() ?: 0L
            albumArt = retriever.embeddedPicture

        } catch (e: Exception) {
            Log.w(TAG, "No se pudieron extraer metadatos de $resourceName: ${e.message}")
            duration = 180000L
        } finally {
            try {
                retriever.release()
                tempFile?.delete()
            } catch (e: Exception) {
                Log.e(TAG, "Error al limpiar recursos: ${e.message}")
            }
        }

        return SongMetadata(title, artist, album, duration, albumArt)
    }

    private fun setupRecyclerView() {
        songAdapter = SongAdapter(songList) { song ->
            onSongClicked(song)
        }

        binding.recyclerViewSongs.apply {
            layoutManager = LinearLayoutManager(this@MainActivity)
            adapter = songAdapter
            setHasFixedSize(true)
        }
    }

    private fun onSongClicked(song: Song) {
        Log.d(TAG, "Canción seleccionada: ${song.title}")

        val intent = Intent(this, PlayerActivity::class.java).apply {
            putExtra("SONG", song)
            putParcelableArrayListExtra("PLAYLIST", ArrayList(songList))
        }
        startActivity(intent)
    }

    private data class SongMetadata(
        val title: String?,
        val artist: String?,
        val album: String?,
        val duration: Long,
        val albumArt: ByteArray?
    )
}