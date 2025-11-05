package com.example.mireproductorconwidgetinteractivo_sag

import android.os.Parcelable
import kotlinx.parcelize.Parcelize
import kotlinx.parcelize.WriteWith

@Parcelize
data class Song(
    val id: Int,
    val title: String,
    val artist: String,
    val album: String,
    val duration: Long,
    val resourceId: Int,
    val albumArt: @WriteWith<ByteArrayParceler> ByteArray?
) : Parcelable {

    fun getDurationFormatted(): String {
        val minutes = (duration / 1000) / 60
        val seconds = (duration / 1000) % 60
        return String.format("%02d:%02d", minutes, seconds)
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (javaClass != other?.javaClass) return false
        other as Song
        if (id != other.id) return false
        return true
    }

    override fun hashCode(): Int {
        return id
    }
}