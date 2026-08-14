package com.example.arcanomovil.data

sealed class HistorialResult {

    data class Ok(
        val ordenes: List<OrdenPhone>
    ) : HistorialResult()

    data class Error(
        val mensaje: String
    ) : HistorialResult()
}