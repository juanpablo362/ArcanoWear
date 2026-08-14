package com.example.arcanowear.data

object SessionRepository {
    var sesion: SesionAuth? = null
        private set

    val accessToken: String?
        get() = sesion?.accessToken

    fun guardar(sesionAuth: SesionAuth) {
        sesion = sesionAuth
    }

    fun logout() {
        sesion = null
    }
}
