package com.example.arcanomovil.data

sealed class UsuariosResult {

    data class Ok(
        val usuarios: List<Usuario>
    ) : UsuariosResult()

    data class Error(
        val mensaje: String
    ) : UsuariosResult()
}

sealed class CrearUsuarioResult {

    data class Ok(
        val usuario: Usuario
    ) : CrearUsuarioResult()

    data class Error(
        val mensaje: String
    ) : CrearUsuarioResult()
}

sealed class ActualizarUsuarioResult {

    object Ok : ActualizarUsuarioResult()

    data class Error(
        val mensaje: String
    ) : ActualizarUsuarioResult()
}

sealed class ToggleUsuarioResult {

    object Ok : ToggleUsuarioResult()

    data class Error(
        val mensaje: String
    ) : ToggleUsuarioResult()
}