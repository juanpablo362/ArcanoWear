package com.example.arcanowear.data

import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path

interface ApiService {

    @GET("api/Salon/watch/pendientes")
    suspend fun watchPendientes(): Response<List<OrdenSalonListaDto>>

    @GET("api/Salon/ordenes/{id}")
    suspend fun obtenerOrden(@Path("id") id: Int): Response<OrdenSalonDetalleDto>

    @POST("api/Salon/watch/ordenes/{id}/recoger")
    suspend fun watchRecoger(@Path("id") id: Int): Response<Any>

    @POST("api/Salon/watch/ordenes/{id}/entregar")
    suspend fun watchEntregar(@Path("id") id: Int): Response<Any>
}
