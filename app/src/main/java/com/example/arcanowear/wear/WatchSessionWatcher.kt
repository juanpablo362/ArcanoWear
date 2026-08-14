package com.example.arcanowear.wear

import android.content.Intent
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.arcanowear.EsperandoSesionActivity
import com.example.arcanowear.MainActivity
import com.google.android.gms.wearable.DataClient
import com.google.android.gms.wearable.DataEvent
import com.google.android.gms.wearable.DataEventBuffer
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.Wearable
import kotlinx.coroutines.launch

class WatchSessionWatcher(
    private val activity: AppCompatActivity,
    private val requiereOperador: Boolean
) : DataClient.OnDataChangedListener {

    private val client = Wearable.getDataClient(activity)

    fun start() {
        client.addListener(this)
        activity.lifecycleScope.launch {
            navegar(WatchSession.operadorActivo(activity))
        }
    }

    fun stop() {
        client.removeListener(this)
    }

    override fun onDataChanged(dataEvents: DataEventBuffer) {
        dataEvents.use { buffer ->
            for (event in buffer) {
                if (event.type != DataEvent.TYPE_CHANGED && event.type != DataEvent.TYPE_DELETED) continue
                if (event.dataItem.uri.path != WearBridgePaths.SESION) continue
                val activo = if (event.type == DataEvent.TYPE_DELETED) {
                    false
                } else {
                    WatchSession.esOperadorActivo(DataMapItem.fromDataItem(event.dataItem).dataMap)
                }
                activity.runOnUiThread { navegar(activo) }
            }
        }
    }

    private fun navegar(activo: Boolean) {
        if (activity.isFinishing) return
        if (requiereOperador && !activo) {
            activity.startActivity(
                Intent(activity, EsperandoSesionActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                }
            )
            activity.finish()
        } else if (!requiereOperador && activo) {
            activity.startActivity(
                Intent(activity, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                }
            )
            activity.finish()
        }
    }
}
