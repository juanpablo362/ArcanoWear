package com.example.arcanomovil.data

import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import java.time.Instant
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.Executors

object HistorialApiClient {

    private val httpClient =
        OkHttpClient()

    private val executor =
        Executors.newSingleThreadExecutor()

    // =========================
    // OBTENER HISTORIAL
    // =========================

    fun obtenerHistorialAsync(
        token: String,
        onResult: (HistorialResult) -> Unit
    ) {

        executor.execute {

            val result =
                obtenerHistorial(token)

            onResult(result)
        }
    }

    private fun obtenerHistorial(
        token: String
    ): HistorialResult {

        return try {

            val request =
                Request.Builder()
                    .url(
                        ApiConfig.SALON_ORDENES_URL
                    )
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
                            parseHistorial(raw)

                        401 ->
                            HistorialResult.Error(
                                "La sesión expiró. Inicia sesión nuevamente."
                            )

                        403 ->
                            HistorialResult.Error(
                                "No tienes permisos para consultar el historial."
                            )

                        else ->
                            HistorialResult.Error(
                                "No se pudo cargar el historial (${response.code})."
                            )
                    }
                }

        } catch (e: Exception) {

            HistorialResult.Error(
                "No se pudo conectar con la API."
            )
        }
    }

    // =========================
    // PARSEAR HISTORIAL
    // =========================

    private fun parseHistorial(
        raw: String
    ): HistorialResult {

        return try {

            val array =
                JSONArray(raw)

            val ordenes =
                mutableListOf<OrdenPhone>()

            for (i in 0 until array.length()) {

                val json =
                    array.getJSONObject(i)

                val estado =
                    mapEstado(
                        json.optString(
                            "estado"
                        )
                    )

                /*
                 * Esta pantalla solamente
                 * muestra historial.
                 */
                if (
                    estado != EstadoOrdenPhone.Entregado &&
                    estado != EstadoOrdenPhone.Pagado &&
                    estado != EstadoOrdenPhone.Cancelado
                ) {
                    continue
                }

                /*
                 * Las órdenes de salón deberían
                 * tener una mesa asociada.
                 */
                if (
                    json.isNull("numeroMesa")
                ) {
                    continue
                }

                val numeroMesa =
                    json.getInt(
                        "numeroMesa"
                    )

                val idPedido =
                    json.getInt(
                        "idPedido"
                    )

                val fechaApi =
                    json.optString(
                        "creado"
                    )

                ordenes.add(
                    OrdenPhone(
                        id =
                            idPedido.toString(),

                        /*
                         * Para las órdenes reales,
                         * el número visible será
                         * el IdPedido.
                         */
                        numeroOrden =
                            idPedido,

                        mesa =
                            numeroMesa,

                        /*
                         * Este dato no se usa
                         * en la pantalla Historial.
                         */
                        personas =
                            0,

                        estado =
                            estado,

                        total =
                            json.optDouble(
                                "total",
                                0.0
                            ),

                        fecha =
                            formatearFecha(
                                fechaApi
                            ),

                        hora =
                            "",

                        /*
                         * La lista tampoco se usa
                         * en item_orden.
                         */
                        productos =
                            emptyList()
                    )
                )
            }

            HistorialResult.Ok(
                ordenes
            )

        } catch (e: Exception) {

            HistorialResult.Error(
                "La respuesta del historial no tiene el formato esperado."
            )
        }
    }

    // =========================
    // ESTADOS
    // =========================

    private fun mapEstado(
        estadoApi: String
    ): EstadoOrdenPhone? {

        return when (
            estadoApi
                .trim()
                .lowercase()
        ) {

            "pendiente" ->
                EstadoOrdenPhone.Pendiente

            "en preparacion",
            "en preparación" ->
                EstadoOrdenPhone.EnPreparacion

            "listo" ->
                EstadoOrdenPhone.Listo

            "recogida" ->
                EstadoOrdenPhone.Recogida

            "entregado" ->
                EstadoOrdenPhone.Entregado

            "pagado" ->
                EstadoOrdenPhone.Pagado

            "cancelado" ->
                EstadoOrdenPhone.Cancelado

            else -> null
        }
    }

    // =========================
    // FECHA
    // =========================

    private fun formatearFecha(
        fechaApi: String
    ): String {

        if (fechaApi.isBlank()) {
            return ""
        }

        val locale =
            Locale(
                "es",
                "MX"
            )

        val salida =
            DateTimeFormatter.ofPattern(
                "dd MMM yyyy, HH:mm",
                locale
            )

        /*
         * Primero intentamos interpretar
         * la fecha como UTC.
         */
        try {

            val instant =
                Instant.parse(
                    fechaApi
                )

            return salida
                .withZone(
                    ZoneId.systemDefault()
                )
                .format(
                    instant
                )

        } catch (_: Exception) {
        }

        /*
         * Fallback por si .NET envía
         * un offset explícito.
         */
        try {

            val fecha =
                OffsetDateTime.parse(
                    fechaApi
                )

            return fecha
                .atZoneSameInstant(
                    ZoneId.systemDefault()
                )
                .format(
                    salida
                )

        } catch (_: Exception) {
        }

        /*
         * Último fallback si llega sin
         * indicador de zona horaria.
         */
        try {

            return LocalDateTime
                .parse(
                    fechaApi
                )
                .format(
                    salida
                )

        } catch (_: Exception) {
        }

        return fechaApi
    }
}