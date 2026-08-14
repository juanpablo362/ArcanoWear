package com.example.arcanomovil.data

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.Path

interface ApiService {

    @GET("api/Salon/despachador/ordenes-activas")
    suspend fun obtenerOrdenesActivasSalon(): Response<List<OrdenSalonGestionDto>>

    @PATCH("api/Salon/ordenes/{id}/estado")
    suspend fun actualizarEstadoSalon(
        @Path("id") id: Int,
        @Body dto: OrdenSalonEstadoDto
    ): Response<Any>

    @GET("api/Salon/despachador/historial-dia")
    suspend fun obtenerHistorialDia(): Response<List<HistorialPedidoResponseDto>>
}
