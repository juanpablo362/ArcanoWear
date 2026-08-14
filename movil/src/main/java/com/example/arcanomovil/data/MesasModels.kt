package com.example.arcanomovil.data

sealed class MesasResult {

    data class Ok(
        val mesas: List<Mesa>
    ) : MesasResult()

    data class Error(
        val mensaje: String
    ) : MesasResult()
}

sealed class CrearMesaResult {

    data class Ok(
        val mesa: Mesa
    ) : CrearMesaResult()

    data class Error(
        val mensaje: String
    ) : CrearMesaResult()
}

sealed class CambiarEstadoMesaResult {

    object Ok : CambiarEstadoMesaResult()

    data class Error(
        val mensaje: String
    ) : CambiarEstadoMesaResult()
}