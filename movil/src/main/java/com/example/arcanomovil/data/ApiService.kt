package com.example.arcanomovil.data

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.Path

interface ApiService {

    // 1. Endpoint para obtener el historial del día (Rol: Despachador)
    @GET("api/Pedidos/historial-despachador")
    suspend fun obtenerHistorialDia(): Response<List<HistorialPedidoResponseDto>>

    // 2. Endpoint para cambiar el estado
    @PATCH("api/Pedidos/{id}/estado")
    suspend fun actualizarEstado(
        @Path("id") id: Int,
        @Body nuevoEstado: String
    ): Response<Any>

    // 3. Endpoint para obtener las órdenes activas (Solo Salón)
    @GET("api/Pedidos/activas-salon")
    suspend fun obtenerOrdenesActivasSalon(): Response<List<PedidoDashboardDto>>
}