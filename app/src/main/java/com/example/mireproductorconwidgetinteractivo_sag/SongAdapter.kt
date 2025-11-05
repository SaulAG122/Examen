package com.example.mireproductorconwidgetinteractivo_sag

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.bumptech.glide.load.resource.bitmap.RoundedCorners

class SongAdapter(
    private val songs: List<Song>,
    private val onSongClick: (Song) -> Unit
) : RecyclerView.Adapter<SongAdapter.SongViewHolder>() {

    inner class SongViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val ivAlbumArt: ImageView = itemView.findViewById(R.id.ivAlbumArt)
        private val tvSongTitle: TextView = itemView.findViewById(R.id.tvSongTitle)
        private val tvSongArtist: TextView = itemView.findViewById(R.id.tvSongArtist)
        private val tvSongDuration: TextView = itemView.findViewById(R.id.tvSongDuration)

        fun bind(song: Song) {
            tvSongTitle.text = song.title
            tvSongArtist.text = song.artist
            tvSongDuration.text = song.getDurationFormatted()

            val cornerRadius = itemView.resources.getDimensionPixelSize(R.dimen.card_corner_radius)

            Glide.with(itemView.context)
                .load(song.albumArt)
                .placeholder(R.drawable.ic_music_note_placeholder)
                .error(R.drawable.ic_music_note_placeholder)
                .transform(RoundedCorners(cornerRadius))
                .into(ivAlbumArt)

            itemView.setOnClickListener {
                onSongClick(song)
            }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): SongViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_song, parent, false)
        return SongViewHolder(view)
    }

    override fun onBindViewHolder(holder: SongViewHolder, position: Int) {
        holder.bind(songs[position])
    }

    override fun getItemCount(): Int = songs.size
}