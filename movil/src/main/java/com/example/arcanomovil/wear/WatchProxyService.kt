package com.example.arcanomovil.wear

import com.example.arcanomovil.data.ApiClient
import com.example.arcanomovil.data.Rol
import com.example.arcanomovil.data.SessionRepository
import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.Wearable
import com.google.android.gms.wearable.WearableListenerService
import com.google.gson.Gson
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.json.JSONTokener
import java.nio.charset.StandardCharsets

class WatchProxyService : WearableListenerService() {

    private val gson = Gson()

    override fun onCreate() {
        super.onCreate()
        SessionRepository.init(this)
    }

    override fun onMessageReceived(messageEvent: MessageEvent) {
        SessionRepository.init(this)
        if (messageEvent.path != WearBridgePaths.REQ) return
        val raw = String(messageEvent.data, StandardCharsets.UTF_8)
        val respuesta = runBlocking { procesar(raw) }
        Wearable.getMessageClient(this).sendMessage(
            messageEvent.sourceNodeId,
            WearBridgePaths.RES,
            respuesta.toString().toByteArray(StandardCharsets.UTF_8)
        )
    }

    private suspend fun procesar(raw: String): JSONObject {
        val req = try {
            JSONObject(raw)
        } catch (_: Exception) {
            return error("?", "Petición inválida.")
        }
        val id = req.optString("id", "?")
        val action = req.optString("action")
        val pedidoId = req.optInt("pedidoId", -1)

        val rol = SessionRepository.sesion?.usuario?.rol
        if (rol != Rol.Operador) {
            return error(id, "Inicia sesión como Operador en el teléfono.")
        }

        return try {
            when (action) {
                "pendientes" -> {
                    val response = ApiClient.apiService.watchPendientes()
                    if (response.isSuccessful && response.body() != null) {
                        ok(id, gson.toJson(response.body()))
                    } else {
                        error(id, "No se pudieron cargar pendientes.")
                    }
                }
                "orden" -> {
                    if (pedidoId <= 0) return error(id, "Pedido inválido.")
                    val response = ApiClient.apiService.obtenerOrden(pedidoId)
                    if (response.isSuccessful && response.body() != null) {
                        ok(id, gson.toJson(response.body()))
                    } else {
                        error(id, "Orden no encontrada.")
                    }
                }
                "recoger" -> {
                    if (pedidoId <= 0) return error(id, "Pedido inválido.")
                    val response = ApiClient.apiService.watchRecoger(pedidoId)
                    if (response.isSuccessful) ok(id, null) else error(id, "No se pudo confirmar recolección.")
                }
                "entregar" -> {
                    if (pedidoId <= 0) return error(id, "Pedido inválido.")
                    val response = ApiClient.apiService.watchEntregar(pedidoId)
                    if (response.isSuccessful) ok(id, null) else error(id, "No se pudo confirmar entrega.")
                }
                else -> error(id, "Acción no reconocida.")
            }
        } catch (_: Exception) {
            error(id, "Error de conexión con la API.")
        }
    }

    private fun ok(id: String, dataJson: String?): JSONObject {
        val json = JSONObject().put("id", id).put("ok", true)
        if (dataJson != null) {
            json.put("data", JSONTokener(dataJson).nextValue())
        }
        return json
    }

    private fun error(id: String, mensaje: String): JSONObject {
        return JSONObject()
            .put("id", id)
            .put("ok", false)
            .put("error", mensaje)
    }
}
