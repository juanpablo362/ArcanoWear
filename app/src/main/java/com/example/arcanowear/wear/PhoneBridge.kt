package com.example.arcanowear.wear

import android.content.Context
import com.example.arcanowear.data.OrdenSalonDetalleDto
import com.example.arcanowear.data.OrdenSalonListaDto
import com.google.android.gms.wearable.MessageClient
import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.Wearable
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.nio.charset.StandardCharsets
import java.util.UUID

object PhoneBridge {

    private const val TIMEOUT_MS = 25_000L
    private val gson = Gson()
    private val listaPendientesType = object : TypeToken<List<OrdenSalonListaDto>>() {}.type

    suspend fun pendientes(context: Context): Result<List<OrdenSalonListaDto>> {
        return request(context, "pendientes").map { json ->
            gson.fromJson(json.get("data").toString(), listaPendientesType)
        }
    }

    suspend fun obtenerOrden(context: Context, pedidoId: Int): Result<OrdenSalonDetalleDto> {
        return request(context, "orden", pedidoId).map { json ->
            gson.fromJson(json.getJSONObject("data").toString(), OrdenSalonDetalleDto::class.java)
        }
    }

    suspend fun recoger(context: Context, pedidoId: Int): Result<Unit> {
        return request(context, "recoger", pedidoId).map { }
    }

    suspend fun entregar(context: Context, pedidoId: Int): Result<Unit> {
        return request(context, "entregar", pedidoId).map { }
    }

    private suspend fun request(
        context: Context,
        action: String,
        pedidoId: Int? = null
    ): Result<JSONObject> {
        val id = UUID.randomUUID().toString()
        val deferred = CompletableDeferred<JSONObject>()
        val messageClient = Wearable.getMessageClient(context)
        val listener = MessageClient.OnMessageReceivedListener { event: MessageEvent ->
            if (event.path != WearBridgePaths.RES) return@OnMessageReceivedListener
            val json = try {
                JSONObject(String(event.data, StandardCharsets.UTF_8))
            } catch (_: Exception) {
                return@OnMessageReceivedListener
            }
            if (json.optString("id") == id && !deferred.isCompleted) {
                deferred.complete(json)
            }
        }

        messageClient.addListener(listener)
        return try {
            val nodo = Wearable.getNodeClient(context).connectedNodes.await()
                .firstOrNull { it.isNearby }
                ?: Wearable.getNodeClient(context).connectedNodes.await().firstOrNull()
                ?: return Result.failure(IllegalStateException("Teléfono no conectado."))

            val payload = JSONObject()
                .put("id", id)
                .put("action", action)
            if (pedidoId != null) {
                payload.put("pedidoId", pedidoId)
            }

            messageClient.sendMessage(
                nodo.id,
                WearBridgePaths.REQ,
                payload.toString().toByteArray(StandardCharsets.UTF_8)
            ).await()

            val json = withTimeout(TIMEOUT_MS) { deferred.await() }
            if (json.optBoolean("ok")) {
                Result.success(json)
            } else {
                Result.failure(IllegalStateException(json.optString("error", "Error en el teléfono.")))
            }
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            messageClient.removeListener(listener)
        }
    }
}
