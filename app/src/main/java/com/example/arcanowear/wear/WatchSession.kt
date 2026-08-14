package com.example.arcanowear.wear

import android.content.Context
import com.google.android.gms.wearable.DataMap
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.Wearable
import kotlinx.coroutines.tasks.await

object WatchSession {

    fun esOperadorActivo(map: DataMap): Boolean {
        return map.getBoolean("activo", false) &&
            map.getString("rol").orEmpty().equals("Operador", ignoreCase = true)
    }

    suspend fun operadorActivo(context: Context): Boolean {
        val buffer = Wearable.getDataClient(context).dataItems.await()
        buffer.use { items ->
            for (item in items) {
                if (item.uri.path == WearBridgePaths.SESION) {
                    return esOperadorActivo(DataMapItem.fromDataItem(item).dataMap)
                }
            }
        }
        return false
    }
}
