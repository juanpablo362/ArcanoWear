package com.example.arcanomovil.data

import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

object ApiClient {
    // IMPORTANTE: Esta es la IP base de tu API en .NET.
    // Si estás probando la app en el emulador de Android Studio y la API corre en tu misma PC,
    // utiliza "http://10.0.2.2:5000/". (Cambia el 5000 por el puerto real que use tu API en Visual Studio).
    // Si ya tienen la API subida a la nube, pon esa URL aquí.
    private const val BASE_URL = "http://10.0.2.2:5000/"

    private val retrofit: Retrofit by lazy {
        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
    }

    val apiService: ApiService by lazy {
        retrofit.create(ApiService::class.java)
    }
}