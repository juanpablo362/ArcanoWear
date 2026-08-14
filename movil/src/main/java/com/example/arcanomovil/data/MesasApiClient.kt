package com.example.arcanomovil.data

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.Executors

object MesasApiClient {

    private val httpClient =
        OkHttpClient()

    private val executor =
        Executors.newSingleThreadExecutor()

    private val jsonMediaType =
        "application/json; charset=utf-8".toMediaType()

    // =========================
    // LISTAR MESAS
    // =========================

    fun listarMesasAsync(
        token: String,
        onResult: (MesasResult) -> Unit
    ) {
        executor.execute {
            onResult(
                listarMesas(token)
            )
        }
    }

    private fun listarMesas(
        token: String
    ): MesasResult {

        return try {

            val request =
                Request.Builder()
                    .url(ApiConfig.MESAS_URL)
                    .get()
                    .addHeader(
                        "Authorization",
                        "Bearer $token"
                    )
                    .addHeader(
                        "Accept",
                        "application/json"
                    )
                    .build()

            httpClient
                .newCall(request)
                .execute()
                .use { response ->

                    val raw =
                        response.body
                            ?.string()
                            .orEmpty()

                    when (response.code) {

                        200 ->
                            parseMesas(raw)

                        401 ->
                            MesasResult.Error(
                                "La sesión expiró."
                            )

                        403 ->
                            MesasResult.Error(
                                "No tienes permisos para consultar mesas."
                            )

                        else ->
                            MesasResult.Error(
                                "No se pudieron cargar las mesas (${response.code})."
                            )
                    }
                }

        } catch (e: Exception) {

            MesasResult.Error(
                "No se pudo conectar con la API."
            )
        }
    }

    // =========================
    // CREAR MESA
    // =========================

    fun crearMesaAsync(
        token: String,
        numero: Int,
        onResult: (CrearMesaResult) -> Unit
    ) {
        executor.execute {

            onResult(
                crearMesa(
                    token,
                    numero
                )
            )
        }
    }

    private fun crearMesa(
        token: String,
        numero: Int
    ): CrearMesaResult {

        return try {

            val json =
                JSONObject()
                    .put(
                        "numero",
                        numero
                    )

            /*
             * No necesitamos mandar estado.
             * La API usa Disponible
             * automáticamente.
             */
            val body =
                json.toString()
                    .toRequestBody(
                        jsonMediaType
                    )

            val request =
                Request.Builder()
                    .url(ApiConfig.MESAS_URL)
                    .post(body)
                    .addHeader(
                        "Authorization",
                        "Bearer $token"
                    )
                    .addHeader(
                        "Accept",
                        "application/json"
                    )
                    .build()

            httpClient
                .newCall(request)
                .execute()
                .use { response ->

                    val raw =
                        response.body
                            ?.string()
                            .orEmpty()

                    when (response.code) {

                        201 -> {

                            val mesa =
                                parseMesa(
                                    JSONObject(raw)
                                )

                            if (mesa != null) {

                                CrearMesaResult.Ok(
                                    mesa
                                )

                            } else {

                                CrearMesaResult.Error(
                                    "La mesa se creó, pero la respuesta no es válida."
                                )
                            }
                        }

                        400 ->
                            CrearMesaResult.Error(
                                obtenerMensajeError(raw)
                                    ?: "No se pudo crear la mesa."
                            )

                        401 ->
                            CrearMesaResult.Error(
                                "La sesión expiró."
                            )

                        403 ->
                            CrearMesaResult.Error(
                                "No tienes permisos para crear mesas."
                            )

                        else ->
                            CrearMesaResult.Error(
                                "Error al crear la mesa (${response.code})."
                            )
                    }
                }

        } catch (e: Exception) {

            CrearMesaResult.Error(
                "No se pudo conectar con la API."
            )
        }
    }

    // =========================
    // CAMBIAR ESTADO
    // =========================

    fun cambiarEstadoAsync(
        token: String,
        id: String,
        estado: EstadoMesa,
        onResult: (CambiarEstadoMesaResult) -> Unit
    ) {
        executor.execute {

            onResult(
                cambiarEstado(
                    token,
                    id,
                    estado
                )
            )
        }
    }

    private fun cambiarEstado(
        token: String,
        id: String,
        estado: EstadoMesa
    ): CambiarEstadoMesaResult {

        val mesaId =
            id.toIntOrNull()
                ?: return CambiarEstadoMesaResult.Error(
                    "El identificador de la mesa no es válido."
                )

        val estadoApi =
            when (estado) {

                EstadoMesa.Disponible ->
                    "Disponible"

                EstadoMesa.Ocupada ->
                    "Ocupada"

                EstadoMesa.Reservada ->
                    "Reservada"
            }

        return try {

            val json =
                JSONObject()
                    .put(
                        "estado",
                        estadoApi
                    )

            val body =
                json.toString()
                    .toRequestBody(
                        jsonMediaType
                    )

            val url =
                "${ApiConfig.MESAS_URL}/$mesaId/estado"

            val request =
                Request.Builder()
                    .url(url)
                    .patch(body)
                    .addHeader(
                        "Authorization",
                        "Bearer $token"
                    )
                    .addHeader(
                        "Accept",
                        "application/json"
                    )
                    .build()

            httpClient
                .newCall(request)
                .execute()
                .use { response ->

                    val raw =
                        response.body
                            ?.string()
                            .orEmpty()

                    when (response.code) {

                        200 ->
                            CambiarEstadoMesaResult.Ok

                        400 ->
                            CambiarEstadoMesaResult.Error(
                                obtenerMensajeError(raw)
                                    ?: "Estado de mesa inválido."
                            )

                        401 ->
                            CambiarEstadoMesaResult.Error(
                                "La sesión expiró."
                            )

                        403 ->
                            CambiarEstadoMesaResult.Error(
                                "No tienes permisos para modificar mesas."
                            )

                        404 ->
                            CambiarEstadoMesaResult.Error(
                                "La mesa ya no existe."
                            )

                        else ->
                            CambiarEstadoMesaResult.Error(
                                "No se pudo cambiar el estado (${response.code})."
                            )
                    }
                }

        } catch (e: Exception) {

            CambiarEstadoMesaResult.Error(
                "No se pudo conectar con la API."
            )
        }
    }

    // =========================
    // PARSEO
    // =========================

    private fun parseMesas(
        raw: String
    ): MesasResult {

        return try {

            val array =
                JSONArray(raw)

            val mesas =
                mutableListOf<Mesa>()

            for (i in 0 until array.length()) {

                val mesa =
                    parseMesa(
                        array.getJSONObject(i)
                    )

                if (mesa != null) {
                    mesas.add(mesa)
                }
            }

            MesasResult.Ok(
                mesas.sortedBy {
                    it.numero
                }
            )

        } catch (e: Exception) {

            MesasResult.Error(
                "La respuesta de mesas no tiene el formato esperado."
            )
        }
    }

    private fun parseMesa(
        json: JSONObject
    ): Mesa? {

        val estado =
            when (
                json.optString("estado")
                    .trim()
                    .lowercase()
            ) {

                "disponible" ->
                    EstadoMesa.Disponible

                "ocupada" ->
                    EstadoMesa.Ocupada

                "reservada" ->
                    EstadoMesa.Reservada

                else -> null
            }

        if (estado == null) {
            return null
        }

        return Mesa(
            id =
                json.getInt(
                    "idMesa"
                ).toString(),

            numero =
                json.getInt(
                    "numero"
                ),

            estado = estado
        )
    }

    private fun obtenerMensajeError(
        raw: String
    ): String? {

        if (raw.isBlank()) {
            return null
        }

        return try {

            JSONObject(raw)
                .optString(
                    "mensaje"
                )
                .ifBlank {
                    null
                }

        } catch (e: Exception) {
            null
        }
    }
}