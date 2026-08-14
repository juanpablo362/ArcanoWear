package com.example.arcanowear.data

data class SesionAuth(
    val accessToken: String,
    val refreshToken: String,
    val expiresIn: Int,
    val operadorId: Int,
    val nombre: String
)

sealed class LoginResult {
    data class Ok(val sesion: SesionAuth) : LoginResult()
    data class Error(val mensaje: String) : LoginResult()
}
