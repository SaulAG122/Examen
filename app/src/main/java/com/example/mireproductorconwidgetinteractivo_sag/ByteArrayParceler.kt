package com.example.mireproductorconwidgetinteractivo_sag

import android.os.Parcel
import kotlinx.parcelize.Parceler

object ByteArrayParceler : Parceler<ByteArray?> {
    override fun create(parcel: Parcel): ByteArray? {
        val size = parcel.readInt()
        return if (size >= 0) {
            ByteArray(size).apply {
                parcel.readByteArray(this)
            }
        } else {
            null
        }
    }

    override fun ByteArray?.write(parcel: Parcel, flags: Int) {
        if (this != null) {
            parcel.writeInt(size)
            parcel.writeByteArray(this)
        } else {
            parcel.writeInt(-1)
        }
    }
}