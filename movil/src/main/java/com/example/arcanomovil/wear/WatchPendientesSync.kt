package com.example.arcanomovil.wear

import android.content.Context
import com.example.arcanomovil.data.ApiClient
import com.example.arcanomovil.data.Rol
import com.example.arcanomovil.data.SessionRepository
import com.google.android.gms.wearable.PutDataMapRequest
import com.google.android.gms.wearable.Wearable
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

object WatchPendientesSync {

    private const val INTERVALO_MS = 8_000L

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var syncJob: Job? = null
    private var ultimaHuella = ""

    fun sincronizar(context: Context) {
        syncJob?.cancel()
        ultimaHuella = ""

        if (SessionRepository.sesion?.usuario?.rol != Rol.Operador) {
            return
        }

        val appContext = context.applicationContext
        syncJob = scope.launch {
            while (isActive) {
                publicarSiCambio(appContext)
                delay(INTERVALO_MS)
            }
        }
    }

    fun detener() {
        syncJob?.cancel()
        syncJob = null
        ultimaHuella = ""
    }

    private suspend fun publicarSiCambio(context: Context) {
        if (SessionRepository.sesion?.usuario?.rol != Rol.Operador) {
            detener()
            return
        }

        try {
            val response = ApiClient.apiService.watchPendientes()
            if (!response.isSuccessful) return

            val pendientes = response.body().orEmpty()
            val huella = pendientes.joinToString("|") { "${it.idPedido}:${it.estado}" }
            if (huella == ultimaHuella) return

            ultimaHuella = huella
            val ultimoListo = pendientes.lastOrNull {
                it.estado.equals("Listo", ignoreCase = true)
            }
            val request = PutDataMapRequest.create(WearBridgePaths.PENDIENTES)
            request.dataMap.putLong("ts", System.currentTimeMillis())
            request.dataMap.putInt("count", pendientes.size)
            request.dataMap.putInt("ultimoListoId", ultimoListo?.idPedido ?: -1)
            request.dataMap.putInt("ultimoListoMesa", ultimoListo?.numeroMesa ?: -1)
            Wearable.getDataClient(context)
                .putDataItem(request.asPutDataRequest().setUrgent())
        } catch (_: Exception) {
        }
    }
}
