package com.example.arcanomovil.wear

import android.content.Context
import com.example.arcanomovil.data.Rol
import com.example.arcanomovil.data.SesionAuth
import com.google.android.gms.wearable.PutDataMapRequest
import com.google.android.gms.wearable.Wearable

object WatchSessionSync {

    fun publicar(context: Context, sesion: SesionAuth?) {
        val operadorActivo = sesion?.usuario?.rol == Rol.Operador
        val request = PutDataMapRequest.create(WearBridgePaths.SESION)
        request.dataMap.putBoolean("activo", operadorActivo)
        request.dataMap.putString("rol", sesion?.usuario?.rol?.name.orEmpty())
        request.dataMap.putString("nombre", sesion?.usuario?.nombre.orEmpty())
        request.dataMap.putLong("ts", System.currentTimeMillis())
        Wearable.getDataClient(context.applicationContext)
            .putDataItem(request.asPutDataRequest().setUrgent())
    }
}
