package com.example.arcanomovil.data

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Path

interface ApiService {

    @GET("api/Mesas")
    suspend fun listarMesas(): Response<List<MesaDto>>

    @GET("api/Productos")
    suspend fun listarProductos(): Response<List<ProductoDto>>

    @POST("api/Salon/ordenes")
    suspend fun crearOrdenSalon(@Body dto: OrdenSalonCrearDto): Response<OrdenSalonDetalleDto>

    @GET("api/Salon/operador/mesas-cobro-pendiente")
    suspend fun mesasCobroPendiente(): Response<List<MesaCobroPendienteDto>>

    @GET("api/Salon/mesas/{id}/cuenta")
    suspend fun obtenerCuentaMesa(@Path("id") mesaId: Int): Response<CuentaMesaDto>

    @POST("api/Salon/mesas/{id}/cerrar")
    suspend fun cerrarMesa(@Path("id") id: Int, @Body dto: CerrarMesaDto): Response<Any>

    @GET("api/Salon/operador/historial-dia")
    suspend fun historialOperadorDia(): Response<List<HistorialPedidoResponseDto>>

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
